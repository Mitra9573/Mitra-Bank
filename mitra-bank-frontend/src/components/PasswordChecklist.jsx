import { passwordChecks } from '../utils/validation';

export default function PasswordChecklist({ password, id = 'passwordHelp' }) {
    return (
        <ul className="list-unstyled small mt-2 mb-0" id={id}>
            {passwordChecks(password).map(rule => (
                <li key={rule.key} className={rule.valid ? 'text-success' : password ? 'text-danger' : 'text-secondary'}>
                    <i className={`bi ${rule.valid ? 'bi-check-circle-fill' : 'bi-circle'} me-2`} aria-hidden="true" />
                    {rule.label}
                </li>
            ))}
        </ul>
    );
}
