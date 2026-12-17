import api from '../api/axiosInstance';

export const getAuditLogs = async (
    page = 0,
    size = 10
) => {

    const response = await api.get(

        '/audit-logs',

        { params: { page, size } }

    );

    return response.data;

};