import axiosInstance from '../api/axiosInstance';

export const checkBackendHealth = async () => {

    const response = await axiosInstance.get('/health');

    return response.data;

};

