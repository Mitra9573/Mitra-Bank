import api from '../api/axiosInstance';

export async function getTransferOptions(signal) {
    const response = await api.get('/transfers/options', { signal });
    return response.data;
}

export async function transferMoney(transferData, idempotencyKey) {
    if (!idempotencyKey) throw new Error('An idempotency key is required.');
    const response = await api.post('/payments/transfer', transferData, {
        headers: { 'Idempotency-Key': idempotencyKey }
    });
    return response.data;
}