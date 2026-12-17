import { Link } from 'react-router-dom';

export default function Unauthorized() {

    return (

        <div className="text-center p-5">

            <h1>403</h1>

            <h3>Access Denied</h3>

            <p>You do not have permission to access this page.</p>

            <Link to="/login">Return to Login</Link>

        </div>

    );

}