export default function StatusBadge({ status }) {

    const colors = {

        ACTIVE: 'success',

        SUCCESS: 'success',

        COMPLETED: 'success',

        MATCHED: 'success',

        BLOCKED: 'danger',

        FAILED: 'danger',

        HIGH: 'danger',

        MISMATCH: 'danger',

        CLOSED: 'secondary',

        INACTIVE: 'secondary',

        REVIEWED: 'secondary',

        PENDING: 'warning',

        OPEN: 'warning',

        MEDIUM: 'warning'

    };

    return (

        <span
            className={`badge text-bg-${
                colors[status] || 'secondary'
            }`}
        >

            {status || 'UNKNOWN'}

        </span>

    );

}