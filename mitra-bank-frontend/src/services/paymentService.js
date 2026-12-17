import api from '../api/axiosInstance';

// Fund transfer API

export const transferFunds = async (
    transferRequest,
    idempotencyKey
) => {

    const response = await api.post(
        '/payments/transfer',
        transferRequest,
        {
            headers: {
                'Idempotency-Key': idempotencyKey
            }
        }
    );

    return response.data;
};