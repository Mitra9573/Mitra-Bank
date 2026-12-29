import api from '../api/axiosInstance';

export const login = async (request) => {
    const response = await api.post(
        '/auth/login',
        request,
        { timeout: 90000 }
    );

    return response.data;
};

export const requestRegistrationOtp = async (email, phone) => {
    const response = await api.post(
        '/auth/register/otp/request',
        { email, ...(phone ? { phone } : {}) }
    );

    return response.data;
};

export const register = async (request) => {
    const response = await api.post(
        '/auth/register',
        request
    );

    return response.data;
};

