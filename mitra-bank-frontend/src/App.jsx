import AppRoutes from './routes/AppRoutes';
import PushNotificationControl from './components/PushNotificationControl';
import DemoSmsControl from './components/DemoSmsControl';

export default function App() {
    return (
        <>
            <PushNotificationControl />
            <DemoSmsControl />
            <AppRoutes />
        </>
    );
}