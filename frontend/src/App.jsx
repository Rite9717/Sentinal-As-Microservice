import { useState } from 'react';
import LoginPage from './pages/LoginPage.jsx';
import InstanceConsole from './pages/InstanceConsole.jsx';
import IncidentConsole from './pages/IncidentConsole.jsx';
import RemediationConsole from './pages/RemediationConsole.jsx';

export default function App() {
  const [session, setSession] = useState(null);
  const [screen, setScreen] = useState('instances');
  const [focusTaskId, setFocusTaskId] = useState(null);

  function handleNavigate(next, extras) {
    setScreen(next);
    setFocusTaskId(extras?.taskId ?? null);
  }

  if (!session?.token) {
    return <LoginPage onAuthenticated={setSession} />;
  }

  if (screen === 'incidents') {
    return <IncidentConsole onLogout={() => setSession(null)} onNavigate={handleNavigate} session={session} />;
  }

  if (screen === 'remediations') {
    return (
      <RemediationConsole
        focusTaskId={focusTaskId}
        onLogout={() => setSession(null)}
        onNavigate={handleNavigate}
        session={session}
      />
    );
  }

  return <InstanceConsole onLogout={() => setSession(null)} onNavigate={handleNavigate} session={session} />;
}
