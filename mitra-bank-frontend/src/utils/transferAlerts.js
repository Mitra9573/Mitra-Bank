
import Swal from 'sweetalert2';
import confetti from 'canvas-confetti';

const currency = (amount) =>
    Number(amount).toLocaleString('en-IN', {
        style: 'currency',
        currency: 'INR'
    });

export const confirmTransfer = async ({
    amount,
    fromAccount,
    beneficiary,
    toAccount,
    balance,
    remainingBalance,
    reason
}) => {

    const details = document.createElement('div');

    details.className = 'transfer-alert-details';

    const information = [
        ['From Account', fromAccount],
        ['Beneficiary', beneficiary],
        ['To Account', toAccount],
        ['Available Balance', currency(balance)],
        ['Transfer Amount', currency(amount)],
        ['Remaining Balance', currency(remainingBalance)],
        ['Reason', reason || 'N/A']
    ];

    information.forEach(([label, value]) => {

        const row = document.createElement('div');
        row.className = 'transfer-alert-row';

        const labelElement = document.createElement('span');
        labelElement.textContent = label;

        const valueElement = document.createElement('strong');
        valueElement.textContent = value;

        if (label === 'Remaining Balance') {
            valueElement.className = 'remaining-balance';
        }

        row.append(labelElement, valueElement);
        details.appendChild(row);
    });

    return Swal.fire({

        title: 'Confirm Fund Transfer',

        html: details,

        icon: 'question',

        background: '#0b2035',

        color: '#ffffff',

        width: 520,

        showCancelButton: true,

        confirmButtonText: 'Confirm Transfer',

        cancelButtonText: 'Cancel',

        confirmButtonColor: '#2563eb',

        cancelButtonColor: '#475569',

        reverseButtons: true,

        focusCancel: true,

        allowOutsideClick: false,

        customClass: {
            popup: 'bank-alert-popup'
        }

    });
};

export const transferSuccess = async (response) => {

    if (response.status !== 'SUCCESS') {
        return;
    }

    confetti({
        particleCount: 150,
        spread: 85,
        origin: { y: 0.6 },
        colors: [
            '#22c55e',
            '#2563eb',
            '#38bdf8',
            '#fbbf24'
        ]
    });

    await Swal.fire({

        icon: 'success',

        title: 'Transfer Successful!',

        text:
            `${currency(response.amount)} transferred successfully.\n` +
            `Reference: ${response.referenceNumber}`,

        background: '#0b2035',

        color: '#ffffff',

        confirmButtonText: 'Done',

        confirmButtonColor: '#16a34a',

        allowOutsideClick: false,

        customClass: {
            popup: 'bank-alert-popup'
        }
    });
};

export const transferError = async (message) => {

    await Swal.fire({

        icon: 'error',

        title: 'Transfer Not Confirmed',

        text: message,

        background: '#0b2035',

        color: '#ffffff',

        confirmButtonText: 'Close',

        confirmButtonColor: '#dc2626',

        customClass: {
            popup: 'bank-alert-popup'
        }

    });
};
