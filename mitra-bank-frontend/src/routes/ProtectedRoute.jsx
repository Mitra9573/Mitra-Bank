import {
    Navigate,
    Outlet
} from 'react-router-dom';

import { useAuth } from '../context/AuthContext';

export default function ProtectedRoute({
    allowedRoles = []
}) {

    const { user } = useAuth();

    // Check authentication

    if (!user) {

        return <Navigate to="/login" replace />;

    }

    // Check authorization

    if (
        allowedRoles.length > 0 &&
        !allowedRoles.includes(user.role)
    ) {

        return <Navigate to="/unauthorized" replace />;

    }

    // Render protected page

    return <Outlet />;

}