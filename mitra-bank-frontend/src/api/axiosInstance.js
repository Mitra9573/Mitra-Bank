import axios from 'axios';

import { getToken, clearToken } from './tokenStore';

// Endpoints that must NOT receive the Authorization header.
// The paths are relative to baseURL, exactly as the services call them.
const PUBLIC_ENDPOINTS = [
    '/auth/login',
    '/auth/register',
    '/auth/register/otp/request',
    '/auth/forgot-password',
    '/auth/reset-password',
    '/health'
];

// Compare only the path, so "/auth/login?x=1" still matches.
const isPublicRequest = (url) => {
    if (!url) {
        return false;
    }

    const path = url.split('?')[0];

    return PUBLIC_ENDPOINTS.includes(path);
};

const api = axios.create({
    baseURL: import.meta.env.VITE_API_BASE_URL || '/api',
    timeout: 90000,
    headers: {
        'Content-Type': 'application/json'
    }
});

// ==========================================
// REQUEST INTERCEPTOR
// ==========================================

api.interceptors.request.use(
    config => {

        // File uploads (profile photo): remove the default JSON header
        // so the browser can add the multipart boundary itself.
        if (
            typeof FormData !== 'undefined' &&
            config.data instanceof FormData
        ) {
            config.headers.delete('Content-Type');
        }

        const token = getToken();

        if (token && !isPublicRequest(config.url)) {
            config.headers.Authorization = `Bearer ${token}`;

            // Remember which token this request used, so a late 401
            // from an old session cannot log out a newer session.
            config.sessionToken = token;
        }

        return config;
    },
    error => Promise.reject(error)
);

// ==========================================
// RESPONSE INTERCEPTOR
// ==========================================

api.interceptors.response.use(
    response => response,
    error => {

        if (
            error.response?.status === 401 &&
            error.config?.sessionToken &&
            error.config.sessionToken === getToken()
        ) {
            clearToken();
            window.dispatchEvent(new Event('bank:session-expired'));
        }

        // Do not automatically retry transfers or clear the token on 403.
        return Promise.reject(error);
    }
);

export default api;