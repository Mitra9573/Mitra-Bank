import api from '../api/axiosInstance';

export const transferFunds = async (transferRequest, idempotencyKey) => {
    try {
        const response = await api.post(
            '/payments/transfer',
            transferRequest,
            {
                headers: {
                    'Content-Type': 'application/json',
                    'Idempotency-Key': idempotencyKey
                }
            }
        );

        const data = response.data;

        // Preserve backend fields and map aliases used by FundTransfer.jsx.
        // Do not invent a balance or a SUCCESS result.
        return {
            ...data,
            remainingBalance: data?.remainingBalance ?? data?.senderBalance,
            toAccountNumber: data?.toAccountNumber ?? data?.receiverAccountNumber,
            reason: data?.reason ?? transferRequest.reason
        };
    } catch (error) {
        // Do not log JWT tokens, payment payloads or raw payment responses.
        if (import.meta.env.DEV) {
            console.error('Transfer HTTP status:', error.response?.status ?? 'No response');
        }
        // Preserve the original Axios error for the caller's retry logic.
        throw error;
    }
};
