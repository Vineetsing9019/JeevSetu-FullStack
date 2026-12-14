import { createContext, useCallback, useContext, useEffect, useState } from 'react';
import { api, query } from './api';
import { useAuth } from './auth';
import { useViewer } from './location';

// Two small numbers that are checked every 30 seconds while the app is open (no push service):
//  - unseen notifications (the bell on Home)
//  - SOS that need help near me (the badge on the Nearby tab)
const PulseContext = createContext({ unseen: 0, openNear: 0, refresh: () => {} });

export function PulseProvider({ children }) {
  const { user } = useAuth();
  const { viewer, radiusKm } = useViewer();
  const [unseen, setUnseen] = useState(0);
  const [openNear, setOpenNear] = useState(0);

  const refresh = useCallback(async () => {
    if (!user) return;
    try {
      const n = await api('/notifications/count');
      setUnseen(n.count);
    } catch {
      // keep the old number
    }
    if (user.role !== 'ADMIN') {
      try {
        const c = await api('/cases/counts' + query({ lat: viewer.lat, lng: viewer.lng, radiusKm: radiusKm || undefined }));
        setOpenNear(c.open);
      } catch {
        // keep the old number
      }
    }
  }, [user, viewer.lat, viewer.lng, radiusKm]);

  useEffect(() => {
    refresh();
    // check again every 30 s, but only while the tab is visible
    const timer = setInterval(() => {
      if (document.visibilityState === 'visible') refresh();
    }, 30000);
    return () => clearInterval(timer);
  }, [refresh]);

  return (
    <PulseContext.Provider value={{ unseen: user ? unseen : 0, openNear: user ? openNear : 0, refresh, setUnseen }}>
      {children}
    </PulseContext.Provider>
  );
}

export function usePulse() {
  return useContext(PulseContext);
}
