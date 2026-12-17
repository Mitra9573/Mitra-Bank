import { useState, useRef } from 'react';

import { Link, useNavigate } from 'react-router-dom';

import {
    addBeneficiary
} from '../../services/beneficiaryService';

import {
    validateBeneficiary
} from '../../utils/beneficiaryUtils';

import '../../styles/beneficiaries.css';

export default function AddBeneficiary() {

    const navigate = useNavigate();

    const submitting = useRef(false);

    const [form, setForm] = useState({

        beneficiaryName: '',
        accountNumber: '',
        confirmAccountNumber: '',
        bankName: 'Mitra Bank'

    });

    const [errors, setErrors] = useState({});
    const [error, setError] = useState('');
    const [loading, setLoading] = useState(false);

    const handleChange = event => {

        const { name, value } = event.target;

        setForm(previous => ({
            ...previous,
            [name]: value
        }));

        setErrors(previous => ({
            ...previous,
            [name]: ''
        }));

    };

    const handleSubmit = async event => {

        event.preventDefault();

        if (submitting.current) {
            return;
        }

        setError('');

        const validationErrors = validateBeneficiary(form);

        if (
            form.accountNumber.trim() !==
            form.confirmAccountNumber.trim()
        ) {

            validationErrors.confirmAccountNumber =
                'Account numbers do not match.';

        }

        setErrors(validationErrors);

        if (Object.keys(validationErrors).length > 0) {
            return;
        }

        submitting.current = true;
        setLoading(true);

        try {

            await addBeneficiary({

                beneficiaryName:
                    form.beneficiaryName.trim(),

                accountNumber:
                    form.accountNumber.trim(),

                bankName:
                    form.bankName

            });

            navigate('/customer/beneficiaries', {
                replace: true
            });

        } catch (error) {

            if (error.response?.status === 409) {

                setError(
                    error.response?.data?.message ||
                    'Beneficiary already exists or conflicts with an existing record.'
                );

            } else {

                setError(
                    error.response?.data?.message ||
                    'Unable to confirm beneficiary creation. Check your beneficiary list before retrying.'
                );

            }

        } finally {

            submitting.current = false;
            setLoading(false);

        }

    };

    return (

        <div className="beneficiary-container">

            <Link
                to="/customer/beneficiaries"
                className="btn btn-outline-secondary mb-3"
            >
                Back to Beneficiaries
            </Link>

            <div className="beneficiary-form-card">

                <h2>Add Beneficiary</h2>

                <p className="text-secondary">

                    Register a new payment recipient

                </p>

                {error && (

                    <div className="alert alert-danger" role="alert">
                        {error}
                    </div>

                )}

                <form onSubmit={handleSubmit} noValidate>

                    <fieldset disabled={loading}>

                        <div className="mb-3">

                            <label htmlFor="beneficiaryName" className="form-label">
                                Beneficiary Name
                            </label>

                            <input
                                id="beneficiaryName"
                                type="text"
                                name="beneficiaryName"
                                className={`form-control ${
                                    errors.beneficiaryName ? 'is-invalid' : ''
                                }`}
                                value={form.beneficiaryName}
                                onChange={handleChange}
                                maxLength={100}
                            />

                            <div className="invalid-feedback">
                                {errors.beneficiaryName}
                            </div>

                        </div>

                        <div className="mb-3">

                            <label htmlFor="accountNumber" className="form-label">
                                Account Number
                            </label>

                            <input
                                id="accountNumber"
                                type="text"
                                inputMode="numeric"
                                name="accountNumber"
                                className={`form-control ${
                                    errors.accountNumber ? 'is-invalid' : ''
                                }`}
                                value={form.accountNumber}
                                onChange={handleChange}
                                maxLength={20}
                            />

                            <div className="invalid-feedback">
                                {errors.accountNumber}
                            </div>

                        </div>

                        <div className="mb-3">

                            <label htmlFor="confirmAccountNumber" className="form-label">
                                Confirm Account Number
                            </label>

                            <input
                                id="confirmAccountNumber"
                                type="text"
                                inputMode="numeric"
                                name="confirmAccountNumber"
                                className={`form-control ${
                                    errors.confirmAccountNumber ? 'is-invalid' : ''
                                }`}
                                value={form.confirmAccountNumber}
                                onChange={handleChange}
                                maxLength={20}
                            />

                            <div className="invalid-feedback">
                                {errors.confirmAccountNumber}
                            </div>

                        </div>

                        <div className="mb-4">

                            <label htmlFor="bankName" className="form-label">
                                Bank Name
                            </label>

                            <input
                                id="bankName"
                                type="text"
                                name="bankName"
                                className="form-control"
                                value={form.bankName}
                                readOnly
                            />

                        </div>

                        <div className="alert alert-info">

                            <i className="bi bi-shield-check me-2" />

                            Verify the recipient account number
                            before adding the beneficiary.

                        </div>

                        <button
                            type="submit"
                            className="btn btn-primary w-100"
                            disabled={loading}
                        >

                            {loading
                                ? 'Adding Beneficiary...'
                                : 'Add Beneficiary'}

                        </button>

                    </fieldset>

                </form>

            </div>

        </div>

    );

}