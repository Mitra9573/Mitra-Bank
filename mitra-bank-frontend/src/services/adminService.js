import api from '../api/axiosInstance';

export const getAdminDashboard = async () => {

    const response = await api.get('/admin/dashboard');

    return response.data;

};

export const getIntegrityReport = async () => {

    const response = await api.get('/integrity/report');

    return response.data;

};