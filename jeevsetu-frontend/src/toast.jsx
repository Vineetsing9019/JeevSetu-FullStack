import { createContext, useContext, useRef, useState } from 'react';
import { useNavigate } from 'react-router-dom';
import { Icon, Layer } from './ui';

// A banner that drops in at the top of the phone, like a phone notification.
// toast.show('SOS sent')                       -> plain
// toast.show('Could not save', 'danger')       -> red line on the left (a problem)
// toast.show('Marked safe', 'success', 'Thank you for helping!', '/case/4')  -> tap opens the page
const ToastContext = createContext(null);

export function ToastProvider({ children }) {
  const [toast, setToast] = useState(null);
  const timer = useRef(null);

  function show(title, type = 'info', body = '', to = '') {
    clearTimeout(timer.current);
    setToast({ title, type, body, to, id: Date.now() });
    timer.current = setTimeout(() => setToast(null), type === 'danger' ? 5000 : 3500);
  }

  return (
    <ToastContext.Provider value={{ show }}>
      {children}
      {toast && <ToastBanner toast={toast} onClose={() => setToast(null)} />}
    </ToastContext.Provider>
  );
}

function ToastBanner({ toast, onClose }) {
  const nav = useNavigate();
  return (
    <Layer>
      <div className="ntfs" aria-live="polite">
        <div key={toast.id} className={'ntf ntf-' + toast.type} role="status">
          <button type="button" className="ntf-main" onClick={() => { onClose(); if (toast.to) nav(toast.to); }}>
            <b>{toast.title}</b>
            {toast.body && <span>{toast.body}</span>}
          </button>
          <button type="button" className="ntf-x" aria-label="Dismiss" onClick={onClose}>
            <Icon name="close" size={18} />
          </button>
        </div>
      </div>
    </Layer>
  );
}

export function useToast() {
  return useContext(ToastContext);
}
