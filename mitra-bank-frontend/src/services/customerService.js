import api from '../api/axiosInstance';

export const getCustomers = async () => {

    const response = await api.get('/customers');

    return response.data;

};

export const getCustomerById = async id => {

    const response = await api.get(`/customers/${id}`);

    return response.data;

};

export const updateCustomer = async (id, request) => {

    const response = await api.put(
        `/customers/${id}`,
        request
    );

    return response.data;

};

export const deactivateCustomer = async id => {

    await api.delete(`/customers/${id}`);

};