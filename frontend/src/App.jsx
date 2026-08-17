import { useState } from 'react';
import LoginPage from './pages/LoginPage.jsx';
import InstanceConsole from './pages/InstanceConsole.jsx';
import RemediationConsole from './pages/RemediationConsole.jsx';

export default function App() {
  const [session, setSession] = useState(null);
  const [screen, setScreen] = useState('instances');

  if (!session?.token) {
    return <LoginPage onAuthenticated={setSession} />;
  }

  if (screen === 'remediations') {
    return <RemediationConsole onLogout={() => setSession(null)} onNavigate={setScreen} session={session} />;
  }

  return <InstanceConsole onLogout={() => setSession(null)} onNavigate={setScreen} session={session} />;
}
