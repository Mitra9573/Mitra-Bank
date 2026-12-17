// ==========================================
// MITRA BANK - BENEFICIARY UTILITIES
// ==========================================

// 1. Check active beneficiary

export const isActiveBeneficiary = (beneficiary) => {

    return beneficiary?.status === 'ACTIVE';

};

// 2. Check inactive beneficiary

export const isInactiveBeneficiary = (beneficiary) => {

    return beneficiary?.status === 'INACTIVE';

};

// 3. Check blocked beneficiary

export const isBlockedBeneficiary = (beneficiary) => {

    return beneficiary?.status === 'BLOCKED';

};

// 4. Check transfer eligibility

export const canTransferToBeneficiary = (beneficiary) => {

    return isActiveBeneficiary(beneficiary);

};

// 5. Check editing eligibility

export const canEditBeneficiary = (beneficiary) => {

    return isActiveBeneficiary(beneficiary);

};

// 6. Get status badge class

export const getBeneficiaryStatusClass = (status) => {

    switch (status) {

        case 'ACTIVE':
            return 'bg-success';

        case 'INACTIVE':
            return 'bg-secondary';

        case 'BLOCKED':
            return 'bg-danger';

        default:
            return 'bg-warning text-dark';

    }

};

// 7. Get status message

export const getBeneficiaryStatusMessage = (status) => {

    switch (status) {

        case 'ACTIVE':
            return 'Beneficiary is active';

        case 'INACTIVE':
            return 'Beneficiary is deactivated';

        case 'BLOCKED':
            return 'Beneficiary is blocked';

        default:
            return 'Unknown beneficiary status';

    }

};

// 8. Validate beneficiary registration

export const validateBeneficiary = (form) => {

    const errors = {};

    // Validate beneficiary name

    if (!form.beneficiaryName?.trim()) {

        errors.beneficiaryName =
            'Beneficiary name is required.';

    } else if (
        form.beneficiaryName.trim().length > 100
    ) {

        errors.beneficiaryName =
            'Name cannot exceed 100 characters.';

    }

    // Validate account number

    if (!form.accountNumber?.trim()) {

        errors.accountNumber =
            'Account number is required.';

    } else if (
        !/^\d{1,20}$/.test(
            form.accountNumber.trim()
        )
    ) {

        errors.accountNumber =
            'Enter a valid account number.';

    }

    // Validate bank name

    if (!form.bankName?.trim()) {

        errors.bankName =
            'Bank name is required.';

    } else if (
        form.bankName.trim() !== 'Mitra Bank'
    ) {

        errors.bankName =
            'Only Mitra Bank accounts are supported.';

    }

    return errors;

};