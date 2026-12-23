import { StrictMode } from 'react';
import { createRoot } from 'react-dom/client';
import { BrowserRouter } from 'react-router-dom';
import './base.css';
import 'leaflet/dist/leaflet.css';
import './app.css';
import { AuthProvider } from './auth';
import App from './App';
import ErrorBoundary from './components/ErrorBoundary';
import { wakeServer } from './api';
import './pwa'; // installable app + works offline (see pwa.js)

// start waking the free server at once, while the first screen loads
wakeServer();

// "/" on your PC, "/JeevSetu-FullStack" on GitHub Pages
const basename = import.meta.env.BASE_URL.replace(/\/$/, '') || '/';

createRoot(document.getElementById('root')).render(
  <StrictMode>
    <ErrorBoundary>
      <BrowserRouter basename={basename}>
        <AuthProvider>
          <App />
        </AuthProvider>
      </BrowserRouter>
    </ErrorBoundary>
  </StrictMode>,
);
