import api from '../api/axiosInstance';
import { getErrorMessage } from '../utils/errorHandler';

export async function requestPasswordReset(email) {
    const response = await api.post('/auth/forgot-password', { email });
    return response.data;
}
export async function verifyOtp(email, otp) {
    const response = await api.post('/auth/verify-otp', { email, otp });
    return response.data;
}
export async function resetPassword(token, newPassword, confirmPassword) {
    const response = await api.post('/auth/reset-password', { token, newPassword, confirmPassword });
    return response.data;
}
export const getResetError = getErrorMessage;