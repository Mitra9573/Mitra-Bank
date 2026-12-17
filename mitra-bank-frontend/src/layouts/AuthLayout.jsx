import { Outlet } from 'react-router-dom';

import '../styles/auth.css';

import '../styles/premiumGlass.css';
export default function AuthLayout() {

    return (

        <div className="auth-container">

            <div className="auth-card">

                {/* Bank branding */}

                <div className="auth-brand">

                    <div className="auth-logo">

                        <i className="bi bi-bank2" />

                    </div>

                    <h2>Mitra Bank</h2>

                    <p>Digital Banking Platform</p>

                </div>

                {/* Login or Registration page */}

                <Outlet />

                {/* Security information */}

                <div className="auth-security">

                    <i className="bi bi-shield-check" />

                    Digital Banking and Payments

                </div>

                {/* Copyright */}

                <div className="auth-copyright">

                    © {new Date().getFullYear()} Mitra Bank.
                    Application.

                </div>

            </div>

        </div>

    );

}