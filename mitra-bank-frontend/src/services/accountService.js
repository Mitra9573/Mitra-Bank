import api from '../api/axiosInstance';
// 1. Get all customer accounts
export const getCustomerAccounts = async customerId => {

    const response = await api.get(
        `/accounts/customer/${customerId}`
    );

    return response.data;

};
// 2. Get all individual  account details
export const getAccountById = async accountId => {

    const response = await api.get(
        `/accounts/${accountId}`
    );

    return response.data;

};

export const getAccountBalance = async accountId => {

    const response = await api.get(
        `/accounts/${accountId}/balance`
    );

    return response.data;

};

export const createAccount = async request => {

    const response = await api.post(
        '/accounts',
        request
    );

    return response.data;

};

export const updateAccountStatus = async (
    accountId,
    status
) => {

    const response = await api.patch(

        `/accounts/${accountId}/status`,

        { status }

    );

    return response.data;

};