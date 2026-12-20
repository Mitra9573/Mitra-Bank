
import { useEffect, useState } from "react";

import "../../styles/transfer.css";

import {
    getTransferOptions,
    transferMoney
} from "../../services/transferService";

export default function Transfer() {

    const [accounts, setAccounts] = useState([]);
    const [beneficiaries, setBeneficiaries] = useState([]);

    const [fromAccountId, setFromAccountId] = useState("");
    const [beneficiaryId, setBeneficiaryId] = useState("");
    const [amount, setAmount] = useState("10");
    const [reason, setReason] = useState("NA");

    const [loading, setLoading] = useState(true);
    const [submitting, setSubmitting] = useState(false);

    const [error, setError] = useState("");
    const [success, setSuccess] = useState("");

    useEffect(() => {
        loadTransferOptions();
    }, []);

    const loadTransferOptions = async () => {
        try {
            setLoading(true);
            setError("");

            const data = await getTransferOptions();

            setAccounts(data.accounts || []);
            setBeneficiaries(data.beneficiaries || []);

            if (data.accounts?.length) {
                setFromAccountId(
                    String(data.accounts[0].accountId)
                );
            }

            if (data.beneficiaries?.length) {
                setBeneficiaryId(
                    String(data.beneficiaries[0].beneficiaryId)
                );
            }

        } catch (err) {
            setError(err.message);
        } finally {
            setLoading(false);
        }
    };

    const selectedAccount = accounts.find(
        account =>
            String(account.accountId) === String(fromAccountId)
    );

    const availableBalance = Number(
        selectedAccount?.balance || 0
    );

    const transferAmount = Number(amount || 0);

    const remainingBalance =
        availableBalance - transferAmount;

    const handleTransfer = async (e) => {

        e.preventDefault();

        setError("");
        setSuccess("");

        if (!fromAccountId || !beneficiaryId) {
            setError("Please select account and beneficiary.");
            return;
        }

        if (!Number.isFinite(transferAmount) ||
            transferAmount <= 0) {

            setError("Enter a valid transfer amount.");
            return;
        }

        if (!/^\d+(\.\d{1,2})?$/.test(amount)) {
            setError("Enter an amount with maximum two decimal places.");
            return;
        }

        if (transferAmount > availableBalance) {
            setError("Insufficient balance.");
            return;
        }

        if (!reason.trim()) {
            setError("Please enter transaction reason.");
            return;
        }

        if (reason.trim().length > 255) {
            setError("Reason cannot exceed 255 characters.");
            return;
        }

        try {

            setSubmitting(true);

            const response = await transferMoney({

                fromAccountId: Number(fromAccountId),

                beneficiaryId: Number(beneficiaryId),

                amount: transferAmount,

                reason: reason.trim()

            });

            setSuccess(
                `${response.message}. Reference: ${response.referenceNumber}`
            );

            setAmount("10");
            setReason("NA");

            await loadTransferOptions();

        } catch (err) {

            setError(
                err.message || "Transfer failed. Please try again."
            );

        } finally {

            setSubmitting(false);
        }
    };

    const formatCurrency = (value) => {
        return Number(value || 0).toLocaleString("en-IN", {
            style: "currency",
            currency: "INR"
        });
    };

    if (loading) {
        return <div className="transfer-loading">
            Loading transfer details...
        </div>;
    }

    return (

        <div className="transfer-container">

            <div className="transfer-header">
                <h2>Fund Transfer</h2>
                <p>Send money securely to your beneficiaries</p>
            </div>

            {error && (
                <div className="transfer-error">
                    {error}
                </div>
            )}

            {success && (
                <div className="transfer-success">
                    {success}
                </div>
            )}

            <div className="transfer-card">

                <div className="balance-card">
                    <span>Available Balance</span>

                    <h1>
                        {formatCurrency(availableBalance)}
                    </h1>
                </div>

                <form onSubmit={handleTransfer}>

                    <div className="transfer-grid">

                        <div className="transfer-form-fields">

                            <label>From Account</label>

                            <select
                                value={fromAccountId}
                                onChange={(e) =>
                                    setFromAccountId(e.target.value)
                                }
                                required
                            >
                                <option value="">
                                    Select Account
                                </option>

                                {accounts.map(account => (
                                    <option
                                        key={account.accountId}
                                        value={account.accountId}
                                    >
                                        {account.accountType} - XXXX XXXX {account.accountNumber.slice(-4)} - {formatCurrency(account.balance)}
                                    </option>
                                ))}
                            </select>

                            <label>Select Beneficiary</label>

                            <select
                                value={beneficiaryId}
                                onChange={(e) =>
                                    setBeneficiaryId(e.target.value)
                                }
                                required
                            >
                                <option value="">
                                    Select Beneficiary
                                </option>

                                {beneficiaries.map(beneficiary => (
                                    <option
                                        key={beneficiary.beneficiaryId}
                                        value={beneficiary.beneficiaryId}
                                    >
                                        {beneficiary.beneficiaryName} - XXXX XXXX {beneficiary.accountNumber.slice(-4)}
                                    </option>
                                ))}
                            </select>

                            <label>Transfer Amount</label>

                            <div className="amount-input">
                                <span>₹</span>

                                <input
                                    type="number"
                                    min="0.01"
                                    step="0.01"
                                    value={amount}
                                    onChange={(e) =>
                                        setAmount(e.target.value)
                                    }
                                    required
                                />
                            </div>

                        </div>

                        <div className="transfer-summary">

                            <div>
                                <span>Available Balance</span>
                                <strong>
                                    {formatCurrency(availableBalance)}
                                </strong>
                            </div>

                            <div>
                                <span>Transfer Amount</span>
                                <strong>
                                    {formatCurrency(transferAmount)}
                                </strong>
                            </div>

                            <div>
                                <span>Remaining Balance</span>

                                <strong className={
                                    remainingBalance < 0
                                        ? "negative-balance"
                                        : "positive-balance"
                                }>
                                    {formatCurrency(remainingBalance)}
                                </strong>
                            </div>

                        </div>

                    </div>

                    <label>Transaction Reason</label>

                    <textarea
                        rows="3"
                        maxLength="255"
                        value={reason}
                        onChange={(e) =>
                            setReason(e.target.value)
                        }
                        placeholder="Enter transaction reason"
                        required
                    />

                    <small>
                        {reason.length}/255 characters
                    </small>

                    <button
                        type="submit"
                        disabled={
                            submitting ||
                            !accounts.length ||
                            !beneficiaries.length
                        }
                    >
                        {submitting
                            ? "Processing Transfer..."
                            : "⇄ Transfer Money"}
                    </button>

                </form>

            </div>

        </div>
    );
}
