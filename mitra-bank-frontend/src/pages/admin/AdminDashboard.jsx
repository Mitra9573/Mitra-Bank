import { useState, useEffect } from 'react';

import { getAdminDashboard } from '../../services/adminService';

import Loader from '../../components/common/Loader';

import ErrorMessage from '../../components/common/ErrorMessage';

import { getErrorMessage } from '../../utils/errorHandler';

export default function AdminDashboard() {

    const [data, setData] = useState(null);

    const [loading, setLoading] = useState(true);

    const [error, setError] = useState('');

    const load = async () => {

        setLoading(true);

        setError('');

        try {

            setData(await getAdminDashboard());

        } catch (error) {

            setError(getErrorMessage(error));

        } finally {

            setLoading(false);

        }

    };

    useEffect(() => {

        load();

    }, []);

    if (loading) return <Loader />;

    if (error) {

        return <ErrorMessage message={error} onRetry={load} />;

    }

    return (

        <div className="container-fluid p-4">

            <div className="d-flex justify-content-between mb-4">

                <h2>Admin Dashboard</h2>

                <button

                    className="btn btn-outline-primary"

                    onClick={load}

                >

                    Refresh

                </button>

            </div>

            <div className="row g-3">

                {Object.entries(data || {})

                    .filter(([, value]) =>
                        typeof value === 'number' ||
                        typeof value === 'string'
                    )

                    .map(([key, value]) => (

                        <div className="col-md-4" key={key}>

                            <div className="summary-card">

                                <i className="bi bi-bar-chart" />

                                <p>

                                    {key.replace(/([A-Z])/g, ' $1')}

                                </p>

                                <h3>{value}</h3>

                            </div>

                        </div>

                    ))}

            </div>

        </div>

    );

}