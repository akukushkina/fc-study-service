import { Navigate, Route, Routes } from 'react-router-dom';
import Layout from './components/Layout';
import DecksPage from './pages/DecksPage';
import LoginPage from './pages/LoginPage';
import StudyPage from './pages/StudyPage';
import SummaryPage from './pages/SummaryPage';

export default function App() {
  return (
    <Routes>
      <Route path="/login" element={<LoginPage />} />
      <Route element={<Layout />}>
        <Route path="/" element={<DecksPage />} />
        <Route path="/study/:sessionId" element={<StudyPage />} />
        <Route path="/sessions/:sessionId" element={<SummaryPage />} />
      </Route>
      <Route path="*" element={<Navigate to="/" replace />} />
    </Routes>
  );
}
