export default function Loader({
    message = 'Loading...'
}) {

    return (

        <div className="text-center p-5" role="status">

            <div className="spinner-border text-primary" />

            <p className="mt-3">{message}</p>

        </div>

    );

}