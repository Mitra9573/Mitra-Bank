import { useEffect, useState, useRef } from 'react';

import {
    useParams,
    useNavigate,
    Link
} from 'react-router-dom';

import {
    getBeneficiaryById,
    updateBeneficiary
} from '../../services/beneficiaryService';

import {
    maskAccountNumber
} from '../../utils/currencyFormatter';

import {
    canEditBeneficiary
} from '../../utils/beneficiaryUtils';

import '../../styles/beneficiaries.css';

export default function EditBeneficiary() {

    const { beneficiaryId } = useParams();

    const navigate = useNavigate();

    const submitting = useRef(false);

    const [beneficiary, setBeneficiary] = useState(null);
    const [name, setName] = useState('');
    const [loading, setLoading] = useState(true);
    const [saving, setSaving] = useState(false);
    const [error, setError] = useState('');

    useEffect(() => {

        let active = true;

        setLoading(true);
        setBeneficiary(null);
        setError('');

        const loadBeneficiary = async () => {

            try {

                const data = await getBeneficiaryById(
                    beneficiaryId
                );

                if (active) {

                    setBeneficiary(data);
                    setName(data.beneficiaryName);

                }

            } catch (error) {

                if (active) {

                    setError(
                        error.response?.data?.message ||
                        'Unable to load beneficiary.'
                    );

                }

            } finally {

                if (active) {
                    setLoading(false);
                }

            }

        };

        loadBeneficiary();

        return () => {
            active = false;
        };

    }, [beneficiaryId]);

    const handleSubmit = async event => {

        event.preventDefault();

        if (
            submitting.current ||
            !canEditBeneficiary(beneficiary)
        ) {
            return;
        }

        if (!name.trim() || name.trim().length > 100) {

            setError('Enter a valid beneficiary name.');

            return;

        }

        submitting.current = true;
        setSaving(true);
        setError('');

        try {

            await updateBeneficiary(beneficiaryId, {

                beneficiaryName: name.trim()

            });

            navigate('/customer/beneficiaries', {
                replace: true
            });

        } catch (error) {

            setError(
                error.response?.data?.message ||
                'Unable to confirm update. Check the beneficiary list.'
            );

        } finally {

            submitting.current = false;
            setSaving(false);

        }

    };

    if (loading) {

        return (

            <div className="text-center py-5" role="status">

                <div className="spinner-border text-primary" />

                <p>Loading beneficiary...</p>

            </div>

        );

    }

    return (

        <div className="beneficiary-container">

            <Link
                to="/customer/beneficiaries"
                className="btn btn-outline-secondary mb-3"
            >
                Back to Beneficiaries
            </Link>

            <div className="beneficiary-form-card">

                <h2>Edit Beneficiary</h2>

                {error && (

                    <div className="alert alert-danger" role="alert">
                        {error}
                    </div>

                )}

                {beneficiary && (

                    <form onSubmit={handleSubmit}>

                        {!canEditBeneficiary(beneficiary) && (

                            <div className="alert alert-warning">
                                This beneficiary cannot be edited.
                            </div>

                        )}

                        <div className="mb-3">

                            <label htmlFor="editName" className="form-label">
                                Beneficiary Name
                            </label>

                            <input
                                id="editName"
                                className="form-control"
                                value={name}
                                onChange={event =>
                                    setName(event.target.value)
                                }
                                maxLength={100}
                                disabled={
                                    saving ||
                                    !canEditBeneficiary(beneficiary)
                                }
                            />

                        </div>

                        <div className="mb-3">

                            <label htmlFor="editAccount" className="form-label">
                                Account Number
                            </label>

                            <input
                                id="editAccount"
                                className="form-control"
                                value={maskAccountNumber(
                                    beneficiary.accountNumber
                                )}
                                readOnly
                            />

                        </div>

                        <div className="mb-4">

                            <label htmlFor="editBank" className="form-label">
                                Bank Name
                            </label>

                            <input
                                id="editBank"
                                className="form-control"
                                value={beneficiary.bankName}
                                readOnly
                            />

                        </div>

                        <button
                            type="submit"
                            className="btn btn-primary w-100"
                            disabled={
                                saving ||
                                !canEditBeneficiary(beneficiary)
                            }
                        >

                            {saving
                                ? 'Updating...'
                                : 'Update Beneficiary'}

                        </button>

                    </form>

                )}

            </div>

        </div>

    );

}