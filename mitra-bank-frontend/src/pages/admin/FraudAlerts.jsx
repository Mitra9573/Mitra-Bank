import { useState, useEffect } from 'react';

import {

    getFraudAlerts,

    runFraudScan,

    reviewFraudAlert

} from '../../services/fraudService';

import StatusBadge from '../../components/common/StatusBadge';

import Loader from '../../components/common/Loader';

import { getErrorMessage } from '../../utils/errorHandler';

export default function FraudAlerts() {

    const [alerts, setAlerts] = useState([]);

    const [loading, setLoading] = useState(true);

    const [busy, setBusy] = useState(false);

    const [error, setError] = useState('');

    const [page, setPage] = useState(0);

    const size = 10;

    const load = async () => {

        setLoading(true);

        setError('');

        try {

            const data = await getFraudAlerts(page, size);

            setAlerts(data);

        } catch (error) {

            setError(getErrorMessage(error));

        } finally {

            setLoading(false);

        }

    };

    useEffect(() => {

        load();

    }, [page]);

    const execute = async action => {

        if (busy) return;

        setBusy(true);

        setError('');

        try {

            await action();

            await load();

        } catch (error) {

            setError(getErrorMessage(error));

        } finally {

            setBusy(false);

        }

    };

    return (

        <div className="container-fluid p-4">

            <h2>Fraud Monitoring</h2>

            <button

                className="btn btn-primary my-3"

                disabled={busy}

                onClick={() => execute(runFraudScan)}

            >

                {busy ? 'Processing...' : 'Run Fraud Scan'}

            </button>

            {error && (

                <div className="alert alert-danger">{error}</div>

            )}

            {loading ? <Loader /> : (

                <div className="table-responsive">

                    <table className="table table-hover">

                        <thead>

                            <tr>

                                <th>ID</th>

                                <th>Customer</th>

                                <th>Alert Type</th>

                                <th>Severity</th>

                                <th>Description</th>

                                <th>Status</th>

                                <th>Action</th>

                            </tr>

                        </thead>

                        <tbody>

                            {alerts.map(alert => (

                                <tr key={alert.alertId}>

                                    <td>{alert.alertId}</td>

                                    <td>{alert.customerId}</td>

                                    <td>{alert.alertType}</td>

                                    <td>

                                        <StatusBadge status={alert.severity} />

                                    </td>

                                    <td>{alert.description}</td>

                                    <td>

                                        <StatusBadge status={alert.status} />

                                    </td>

                                    <td>

                                        <button

                                            className="btn btn-sm btn-success"

                                            disabled={
                                                busy || alert.status !== 'OPEN'
                                            }

                                            onClick={() => execute(() =>
                                                reviewFraudAlert(alert.alertId)
                                            )}

                                        >

                                            Mark Reviewed

                                        </button>

                                    </td>

                                </tr>

                            ))}

                        </tbody>

                    </table>

                    {alerts.length === 0 && (

                        <div className="alert alert-info">
                            No fraud alerts found.
                        </div>

                    )}

                    <button

                        className="btn btn-outline-primary me-2"

                        disabled={page === 0 || busy}

                        onClick={() => setPage(page - 1)}

                    >

                        Previous

                    </button>

                    <button

                        className="btn btn-outline-primary"

                        disabled={alerts.length < size || busy}

                        onClick={() => setPage(page + 1)}

                    >

                        Next

                    </button>

                </div>

            )}

        </div>

    );

}