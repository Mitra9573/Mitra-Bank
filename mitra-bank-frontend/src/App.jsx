import AppRoutes from './routes/AppRoutes';
import PushNotificationControl from './components/PushNotificationControl';

export default function App() {
    return (
        <>
            <PushNotificationControl />
            <AppRoutes />
        </>
    );
}
