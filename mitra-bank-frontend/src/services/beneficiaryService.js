import api from '../api/axiosInstance';

// 1. Get all beneficiaries
export const getBeneficiaries = async () => {

    const response = await api.get('/beneficiaries');

    return response.data;

};
// 2. Get beneficiary by ID

export const getBeneficiaryById = async id => {

    const response = await api.get(
        `/beneficiaries/${id}`
    );

    return response.data;

};
// 3. Add beneficiary

export const addBeneficiary = async request => {

    const response = await api.post(
        '/beneficiaries',
        request
    );

    return response.data;

};
// 4. Update beneficiary

export const updateBeneficiary = async (id, request) => {

    const response = await api.put(
        `/beneficiaries/${id}`,
        request
    );

    return response.data;

};

// 5. Deactivate beneficiary

export const deactivateBeneficiary = async (
    beneficiaryId
) => {

    await api.delete(
        `/beneficiaries/${beneficiaryId}`
    );

};
export const deleteBeneficiary = async id => {

    await api.delete(`/beneficiaries/${id}`);

};

export const updateBeneficiaryStatus = async (
    beneficiaryId,
    status
) => {
    const response = await api.patch(
        `/beneficiaries/${beneficiaryId}/status`,
        { status }
    );

    return response.data;
};