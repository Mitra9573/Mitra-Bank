import { useState } from 'react';

import {

    Outlet,
    useLocation

} from 'react-router-dom';

import Navbar from '../components/Navbar';

import Sidebar from '../components/Sidebar';

import { useAuth } from '../context/AuthContext';

import {

    ProfilePhotoProvider

} from '../context/ProfilePhotoContext';

import '../styles/customerLayout.css';

import '../styles/bankingTheme.css';

export default function CustomerLayout() {

    const [sidebarOpen, setSidebarOpen] = useState(false);

    const location = useLocation();

    const { user } = useAuth();

    // Toggle sidebar

    const toggleSidebar = () => {

        setSidebarOpen(previous => !previous);

    };

    // Close sidebar

    const closeSidebar = () => {

        setSidebarOpen(false);

    };

    // Page background

    const getBackgroundClass = () => {

        const path = location.pathname;

        if (path.startsWith('/customer/dashboard')) {

            return 'dashboard-background';

        }

        if (path.startsWith('/customer/accounts')) {

            return 'accounts-background';

        }

        if (path.startsWith('/customer/beneficiaries')) {

            return 'beneficiaries-background';

        }

        if (path.startsWith('/customer/transfer')) {

            return 'transfer-background';

        }

        if (path.startsWith('/customer/transactions')) {

            return 'transactions-background';

        }

        if (path.startsWith('/customer/profile')) {

            return 'dashboard-background';

        }

        return 'dashboard-background';

    };

    if (!user) return null;

    return (

        <ProfilePhotoProvider key={user.customerId}>

            <div className="customer-layout">

                <Navbar
                    onToggleSidebar={toggleSidebar}
                />

                <div className="customer-body">

                    <Sidebar

                        isOpen={sidebarOpen}

                        onClose={closeSidebar}

                    />

                    {sidebarOpen && (

                        <button

                            type="button"

                            className="sidebar-overlay"

                            onClick={closeSidebar}

                            aria-label="Close navigation"

                        />

                    )}

                    <main

                        className={`customer-main banking-page ${getBackgroundClass()}`}

                    >

                        <Outlet />

                    </main>

                </div>

                <footer className="customer-footer">

                    © 2026 Mitra Bank | Digital Banking Application

                </footer>

            </div>

        </ProfilePhotoProvider>

    );

}