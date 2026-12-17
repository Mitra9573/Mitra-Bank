import axios from 'axios';

import {
    getToken,
    clearToken
} from './tokenStore';

const api = axios.create({

    baseURL: import.meta.env.VITE_API_BASE_URL || '/api',

    timeout: 15000,

    headers: {
        'Content-Type': 'application/json'
    }

});

// Request interceptor

api.interceptors.request.use(

    config => {

        const token = getToken();

        const publicRequest = [
            '/auth/login',
            '/auth/register',
            '/health'
        ].includes(config.url);

        if (token && !publicRequest) {

            config.headers.Authorization =
                `Bearer ${token}`;

            config.sessionToken = token;

        }

        return config;

    },

    error => Promise.reject(error)

);

// Response interceptor

api.interceptors.response.use(

    response => response,

    error => {

        if (
            error.response?.status === 401 &&
            error.config?.sessionToken &&
            error.config.sessionToken === getToken()
        ) {

            clearToken();

            window.dispatchEvent(
                new Event('bank:session-expired')
            );

        }

        return Promise.reject(error);

    }

);

export default api;