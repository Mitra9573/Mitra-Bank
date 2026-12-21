import { useState, useEffect, useRef } from 'react';

import { Link } from 'react-router-dom';

import {
    getBeneficiaries,
    deactivateBeneficiary,
    updateBeneficiaryStatus
} from '../../services/beneficiaryService';

import {
    getBeneficiaryStatusClass,
    getBeneficiaryStatusMessage,
    canEditBeneficiary
} from '../../utils/beneficiaryUtils';

import {
    maskAccountNumber
} from '../../utils/currencyFormatter';

import '../../styles/beneficiaries.css';

export default function Beneficiaries() {

    // State management

    const [beneficiaries, setBeneficiaries] = useState([]);
    const [loading, setLoading] = useState(true);
    const [error, setError] = useState('');
    const [actionError, setActionError] = useState('');
    const [success, setSuccess] = useState('');
    const [search, setSearch] = useState('');
    const [statusFilter, setStatusFilter] = useState('ALL');
    const [refreshCount, setRefreshCount] = useState(0);
    const [processing, setProcessing] = useState(false);
    const [processingId, setProcessingId] = useState(null);

    // Prevent duplicate requests

    const processingRef = useRef(false);

    // ==========================================
    // LOAD BENEFICIARIES
    // ==========================================

    useEffect(() => {

        let active = true;

        const loadBeneficiaries = async () => {

            setLoading(true);
            setError('');

            try {

                const data = await getBeneficiaries();

                if (!Array.isArray(data)) {
                    throw new Error('Invalid beneficiary response');
                }

                if (active) {
                    setBeneficiaries(data);
                }

            } catch (error) {

                if (active) {
                    setBeneficiaries([]);
                    setError(
                        error.response?.data?.message ||
                        'Unable to load beneficiaries.'
                    );
                }

            } finally {

                if (active) {
                    setLoading(false);
                }
            }
        };

        loadBeneficiaries();

        return () => {
            active = false;
        };

    }, [refreshCount]);

    // ==========================================
    // REFRESH BENEFICIARIES
    // ==========================================

    const handleRefresh = () => {
        setRefreshCount(previous => previous + 1);
    };

    // ==========================================
    // ACTIVATE / DEACTIVATE BENEFICIARY
    // ==========================================

    const handleStatusChange = async (
        beneficiary,
        newStatus
    ) => {

        // Prevent duplicate API calls

        if (processingRef.current || loading) {
            return;
        }

        // Validate allowed status transitions

        const validTransition =
            (
                beneficiary.status === 'ACTIVE' &&
                newStatus === 'INACTIVE'
            ) ||
            (
                beneficiary.status === 'INACTIVE' &&
                newStatus === 'ACTIVE'
            );

        if (!validTransition) {
            return;
        }

        const action =
            newStatus === 'ACTIVE'
                ? 'Reactivate'
                : 'Deactivate';

        // Confirmation popup

        const confirmed = window.confirm(
            `${action} ${beneficiary.beneficiaryName}?`
        );

        if (!confirmed) {
            return;
        }

        processingRef.current = true;

        setProcessing(true);
        setProcessingId(beneficiary.beneficiaryId);

        setActionError('');
        setSuccess('');

        try {

            if (newStatus === 'ACTIVE') {

                // Reactivate beneficiary

                await updateBeneficiaryStatus(
                    beneficiary.beneficiaryId,
                    'ACTIVE'
                );

            } else {

                // Deactivate beneficiary

                await deactivateBeneficiary(
                    beneficiary.beneficiaryId
                );
            }

            // Display success message

            setSuccess(
                newStatus === 'ACTIVE'
                    ? 'Beneficiary reactivated successfully.'
                    : 'Beneficiary deactivated successfully.'
            );

            // Reload latest data from backend

            setLoading(true);

            handleRefresh();

        } catch (error) {

            setActionError(
                error.response?.data?.message ||
                `Unable to confirm ${action.toLowerCase()}.
                 Refresh and check the beneficiary status.`
            );

        } finally {

            processingRef.current = false;

            setProcessing(false);
            setProcessingId(null);
        }
    };

    // ==========================================
    // SEARCH AND STATUS FILTERING
    // ==========================================

    const filteredBeneficiaries = beneficiaries.filter(
        beneficiary => {

            const keyword = search.trim().toLowerCase();

            const beneficiaryName = String(
                beneficiary.beneficiaryName ?? ''
            ).toLowerCase();

            const accountNumber = String(
                beneficiary.accountNumber ?? ''
            ).toLowerCase();

            const maskedAccountNumber =
                maskAccountNumber(
                    beneficiary.accountNumber
                ).toLowerCase();

            const matchesSearch =
                beneficiaryName.includes(keyword) ||
                accountNumber.includes(keyword) ||
                maskedAccountNumber.includes(keyword);

            const matchesStatus =
                statusFilter === 'ALL' ||
                beneficiary.status === statusFilter;

            return matchesSearch && matchesStatus;
        }
    );

    // ==========================================
    // FRONTEND UI
    // ==========================================

    return (

        <div className="beneficiary-container">

            {/* Page Header */}

            <div className="beneficiary-header">

                <div>
                    <h2>My Beneficiaries</h2>
                    <p>Manage your saved payment recipients</p>
                </div>

                <Link
                    to="/customer/beneficiaries/add"
                    className="btn btn-primary"
                >
                    <i className="bi bi-person-plus me-2" />
                    Add Beneficiary
                </Link>

            </div>

            {/* Success Message */}

            {success && (
                <div className="alert alert-success" role="status">
                    <i className="bi bi-check-circle me-2" />
                    {success}
                </div>
            )}

            {/* Action Error */}

            {actionError && (
                <div className="alert alert-danger" role="alert">
                    <i className="bi bi-exclamation-circle me-2" />
                    {actionError}
                </div>
            )}

            {/* Search and Filters */}

            <div className="bank-beneficiary-filter">

                {/* Search */}

                <input
                    type="search"
                    className="form-control"
                    placeholder="Search name or account number"
                    aria-label="Search beneficiaries"
                    value={search}
                    onChange={event => setSearch(event.target.value)}
                />

                {/* Status Filter */}

                <select
                    className="form-select"
                    aria-label="Filter by status"
                    value={statusFilter}
                    onChange={event => setStatusFilter(event.target.value)}
                >
                    <option value="ALL">All Statuses</option>
                    <option value="ACTIVE">Active</option>
                    <option value="INACTIVE">Inactive</option>
                    <option value="BLOCKED">Blocked</option>
                </select>

                {/* Refresh Button */}

                <button
                    type="button"
                    className="btn btn-outline-primary"
                    onClick={handleRefresh}
                    disabled={loading || processing}
                >
                    <i className="bi bi-arrow-clockwise me-1" />
                    Refresh
                </button>

            </div>

            {/* Loading State */}

            {loading ? (

                <div className="text-center py-5" role="status">

                    <div className="spinner-border text-primary" />

                    <p className="mt-3">Loading beneficiaries...</p>

                </div>

            ) : error ? (

                /* Error State */

                <div className="alert alert-danger mt-3" role="alert">

                    <p>{error}</p>

                    <button
                        type="button"
                        className="btn btn-primary"
                        onClick={handleRefresh}
                    >
                        Try Again
                    </button>

                </div>

            ) : (

                <>

                    {/* Beneficiary Count */}

                    <p className="text-secondary mt-3">
                        Showing {filteredBeneficiaries.length} of{' '}
                        {beneficiaries.length} beneficiaries
                    </p>

                    {/* Empty State */}

                    {filteredBeneficiaries.length === 0 ? (

                        <div className="beneficiary-empty">

                            <i className="bi bi-people fs-1" />

                            <h4>No Beneficiaries Found</h4>

                            <p>
                                {beneficiaries.length === 0
                                    ? 'Add a beneficiary to get started.'
                                    : 'No beneficiaries match your search.'
                                }
                            </p>

                        </div>

                    ) : (

                        /* Beneficiary Cards */

                        <div className="bank-beneficiary-grid">

                            {filteredBeneficiaries.map(beneficiary => (

                                <div
                                    className="beneficiary-card"
                                    key={beneficiary.beneficiaryId}
                                >

                                    {/* Icon and Status */}

                                    <div className="d-flex justify-content-between align-items-center gap-2">

                                        <i className="bi bi-person-circle fs-2 text-primary" />

                                        <span className={`badge ${
                                            getBeneficiaryStatusClass(beneficiary.status)
                                        }`}>
                                            {beneficiary.status}
                                        </span>

                                    </div>

                                    {/* Beneficiary Name */}

                                    <h5 className="mt-3">
                                        {beneficiary.beneficiaryName}
                                    </h5>

                                    {/* Bank Name */}

                                    <p className="text-secondary">
                                        {beneficiary.bankName}
                                    </p>

                                    {/* Account Number */}

                                    <small>Account Number</small>

                                    <h5 className="mt-2">
                                        {maskAccountNumber(beneficiary.accountNumber)}
                                    </h5>

                                    {/* Status Message */}

                                    <p className="text-secondary mt-3">
                                        {getBeneficiaryStatusMessage(beneficiary.status)}
                                    </p>

                                    <hr />

                                    {/* Action Buttons */}

                                    <div className="beneficiary-actions">

                                        {/* EDIT BUTTON */}

                                        {canEditBeneficiary(beneficiary) &&
                                            beneficiary.status === 'ACTIVE' &&
                                            !processing && (

                                            <Link
                                                className="btn btn-outline-primary"
                                                to={`/customer/beneficiaries/${beneficiary.beneficiaryId}/edit`}
                                            >
                                                <i className="bi bi-pencil me-2" />
                                                Edit
                                            </Link>

                                        )}

                                        {/* DEACTIVATE BUTTON */}

                                        {beneficiary.status === 'ACTIVE' && (

                                            <button
                                                type="button"
                                                className="btn btn-outline-danger"
                                                disabled={processing}
                                                onClick={() =>
                                                    handleStatusChange(
                                                        beneficiary,
                                                        'INACTIVE'
                                                    )
                                                }
                                            >
                                                {processingId === beneficiary.beneficiaryId
                                                    ? 'Deactivating...'
                                                    : 'Deactivate'
                                                }
                                            </button>

                                        )}

                                        {/* REACTIVATE BUTTON */}

                                        {beneficiary.status === 'INACTIVE' && (

                                            <button
                                                type="button"
                                                className="btn btn-outline-success"
                                                disabled={processing}
                                                onClick={() =>
                                                    handleStatusChange(
                                                        beneficiary,
                                                        'ACTIVE'
                                                    )
                                                }
                                            >
                                                <i className="bi bi-arrow-clockwise me-2" />
                                                {processingId === beneficiary.beneficiaryId
                                                    ? 'Reactivating...'
                                                    : 'Reactivate'
                                                }
                                            </button>

                                        )}

                                        {/* BLOCKED BENEFICIARY */}

                                        {beneficiary.status === 'BLOCKED' && (

                                            <button
                                                type="button"
                                                className="btn btn-outline-secondary"
                                                disabled
                                            >
                                                <i className="bi bi-lock me-2" />
                                                Blocked
                                            </button>

                                        )}

                                    </div>

                                </div>

                            ))}

                        </div>

                    )}

                </>

            )}

        </div>

    );
}
