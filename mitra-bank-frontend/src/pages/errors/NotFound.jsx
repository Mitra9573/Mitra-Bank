import { Link } from 'react-router-dom';

export default function NotFound() {

    return (

        <div className="text-center p-5">

            <h1>404</h1>

            <h3>Page Not Found</h3>

            <Link to="/">Return to Home</Link>

        </div>

    );

}