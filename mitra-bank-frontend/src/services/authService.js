import api from '../api/axiosInstance';

export const login = async (request) => {
    const response = await api.post(
        '/auth/login',
        request
    );

    return response.data;
};

export const requestRegistrationOtp = async (email) => {
    const response = await api.post(
        '/auth/register/otp/request',
        { email }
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