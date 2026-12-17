export default function Pagination({
    page,
    last,
    onChange
}) {

    return (

        <div className="d-flex justify-content-between mt-4">

            <button

                className="btn btn-outline-primary"

                disabled={page === 0}

                onClick={() => onChange(page - 1)}

            >

                Previous

            </button>

            <span>Page {page + 1}</span>

            <button

                className="btn btn-outline-primary"

                disabled={last}

                onClick={() => onChange(page + 1)}

            >

                Next

            </button>

        </div>

    );

}