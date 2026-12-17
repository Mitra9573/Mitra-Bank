import api from '../api/axiosInstance';

export const runReconciliation = async request => {

    const response = await api.post(
        '/reconciliation/run',
        request
    );

    return response.data;

};

export const getReconciliationBatches = async (
    page = 0,
    size = 10
) => {

    const response = await api.get(

        '/reconciliation/batches',

        { params: { page, size } }

    );

    return response.data;

};

export const getReconciliationBatch = async id => {

    const response = await api.get(
        `/reconciliation/batches/${id}`
    );

    return response.data;

};

export const getReconciliationItems = async (
    id,
    page = 0,
    size = 10
) => {

    const response = await api.get(

        `/reconciliation/batches/${id}/items`,

        { params: { page, size } }

    );

    return response.data;

};