import api from '../api/axiosInstance';

export const getFraudAlerts = async (
    page = 0,
    size = 10
) => {

    const response = await api.get(

        '/fraud/alerts',

        { params: { page, size } }

    );

    return response.data;

};

export const runFraudScan = async () => {

    const response = await api.post('/fraud/scan');

    return response.data;

};

export const reviewFraudAlert = async alertId => {

    await api.patch(
        `/fraud/alerts/${alertId}/review`
    );

};