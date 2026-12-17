export default function ErrorMessage({
    message,
    onRetry
}) {

    if (!message) return null;

    return (

        <div className="alert alert-danger" role="alert">

            <p>{message}</p>

            {onRetry && (

                <button
                    className="btn btn-outline-danger"
                    onClick={onRetry}
                >

                    Try Again

                </button>

            )}

        </div>

    );

}