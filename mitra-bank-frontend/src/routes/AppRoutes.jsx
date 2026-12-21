import {
    Routes,
    Route,
    Navigate
} from 'react-router-dom';

// ==========================================
// LAYOUT IMPORTS
// ==========================================

import AuthLayout from '../layouts/AuthLayout';
import CustomerLayout from '../layouts/CustomerLayout';

// ==========================================
// AUTHENTICATION PAGES
// ==========================================

import Login from '../pages/auth/Login';
import Register from '../pages/auth/Register';
import ForgotPassword from '../pages/auth/ForgotPassword';
import ResetPassword from '../pages/auth/ResetPassword';

// ==========================================
// CUSTOMER ACCOUNT PAGES
// ==========================================

import Dashboard from '../pages/customer/Dashboard';
import Accounts from '../pages/customer/Accounts';
import AccountDetails from '../pages/customer/AccountDetails';

// ==========================================
// BENEFICIARY MANAGEMENT PAGES
// ==========================================

import Beneficiaries from '../pages/customer/Beneficiaries';
import AddBeneficiary from '../pages/customer/AddBeneficiary';
import EditBeneficiary from '../pages/customer/EditBeneficiary';

// ==========================================
// FUND TRANSFER PAGE
// ==========================================

import FundTransfer from '../pages/customer/FundTransfer';

// ==========================================
// TRANSACTION PAGES
// ==========================================

import Transactions from '../pages/customer/Transactions';
import TransactionDetails from '../pages/customer/TransactionDetails';

// ==========================================
// CUSTOMER PROFILE PAGE
// ==========================================

import Profile from '../pages/customer/Profile';

// ==========================================
// PROTECTED ROUTE
// ==========================================

import ProtectedRoute from './ProtectedRoute';

// ==========================================
// MITRA BANK - APPLICATION ROUTING
// ==========================================

export default function AppRoutes() {

    return (

        <Routes>

            {/* ======================================
                1. DEFAULT ROUTE
            ====================================== */}

            <Route
                path="/"
                element={<Navigate to="/login" replace />}
            />

            {/* ======================================
                2. PUBLIC AUTHENTICATION ROUTES
                (no login required)
            ====================================== */}

            <Route element={<AuthLayout />}>

                <Route
                    path="/login"
                    element={<Login />}
                />

                <Route
                    path="/register"
                    element={<Register />}
                />

                <Route
                    path="/forgot-password"
                    element={<ForgotPassword />}
                />

                <Route
                    path="/reset-password"
                    element={<ResetPassword />}
                />

            </Route>

            {/* ======================================
                3. CUSTOMER PROTECTED ROUTES
            ====================================== */}

            <Route
                element={
                    <ProtectedRoute
                        allowedRoles={['CUSTOMER']}
                    />
                }
            >

                <Route
                    path="/customer"
                    element={<CustomerLayout />}
                >

                    {/* Default customer route */}

                    <Route
                        index
                        element={
                            <Navigate
                                to="dashboard"
                                replace
                            />
                        }
                    />

                    {/* ==================================
                        CUSTOMER DASHBOARD
                    ================================== */}

                    <Route
                        path="dashboard"
                        element={<Dashboard />}
                    />

                    {/* ==================================
                        BANK ACCOUNT MANAGEMENT
                    ================================== */}

                    <Route
                        path="accounts"
                        element={<Accounts />}
                    />

                    <Route
                        path="accounts/:accountId"
                        element={<AccountDetails />}
                    />

                    {/* ==================================
                        BENEFICIARY MANAGEMENT
                    ================================== */}

                    <Route
                        path="beneficiaries"
                        element={<Beneficiaries />}
                    />

                    <Route
                        path="beneficiaries/add"
                        element={<AddBeneficiary />}
                    />

                    <Route
                        path="beneficiaries/:beneficiaryId/edit"
                        element={<EditBeneficiary />}
                    />

                    {/* ==================================
                        FUND TRANSFER
                    ================================== */}

                    <Route
                        path="transfer"
                        element={<FundTransfer />}
                    />

                    {/* ==================================
                        TRANSACTION HISTORY
                    ================================== */}

                    <Route
                        path="transactions"
                        element={<Transactions />}
                    />

                    <Route
                        path="transactions/:transactionId"
                        element={<TransactionDetails />}
                    />

                    {/* ==================================
                        CUSTOMER PROFILE
                    ================================== */}

                    <Route
                        path="profile"
                        element={<Profile />}
                    />

                </Route>

            </Route>

            {/* ======================================
                4. ADMIN PROTECTED ROUTES
            ====================================== */}

            <Route
                element={
                    <ProtectedRoute
                        allowedRoles={['ADMIN']}
                    />
                }
            >

                <Route
                    path="/admin/dashboard"
                    element={

                        <div className="container py-5">

                            <h2>Admin Dashboard</h2>

                            <p>
                                Admin dashboard development
                                is coming soon.
                            </p>

                        </div>

                    }
                />

            </Route>

            {/* ======================================
                5. UNAUTHORIZED PAGE
            ====================================== */}

            <Route
                path="/unauthorized"
                element={

                    <div className="container mt-5 text-center">

                        <i className="bi bi-shield-lock text-danger fs-1" />

                        <h2 className="mt-3">
                            403 - Access Denied
                        </h2>

                        <p>
                            You do not have permission
                            to access this page.
                        </p>

                    </div>

                }
            />

            {/* ======================================
                6. PAGE NOT FOUND
            ====================================== */}

            <Route
                path="*"
                element={

                    <div className="container mt-5 text-center">

                        <i className="bi bi-exclamation-triangle text-warning fs-1" />

                        <h2 className="mt-3">
                            404 - Page Not Found
                        </h2>

                        <p>
                            The requested page is unavailable.
                        </p>

                    </div>

                }
            />

        </Routes>

    );

}