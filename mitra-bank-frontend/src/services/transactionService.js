import api from '../api/axiosInstance';

// Get customer transaction history
export const getTransactions = async ({
    page = 0,
    size = 10,
    direction = 'ALL',
    status = 'ALL',
    fromDate = '',
    toDate = ''
} = {}) => {

    const params = {
        page,
        size,
        direction,
        status
    };

    if (fromDate) {
        params.fromDate = fromDate;
    }

    if (toDate) {
        params.toDate = toDate;
    }

    const response = await api.get(
        '/transactions',
        { params }
    );

    return response.data;
};

// Get transaction details by ID
export const getTransactionById = async (
    transactionId
) => {

    const response = await api.get(
        `/transactions/${transactionId}`
    );

    return response.data;
};