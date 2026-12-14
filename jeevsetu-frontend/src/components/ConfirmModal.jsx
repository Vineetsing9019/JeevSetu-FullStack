import { Button, Sheet } from '../ui';

// "Are you sure?" sheet. The safe choice (Cancel / Keep) is the one filled button; the risky one is outlined.
export default function ConfirmModal({ show, title, text, confirmText = 'Yes', cancelText = 'Cancel', danger, busy, onConfirm, onCancel, children }) {
  return (
    <Sheet open={show} onClose={onCancel} title={title}
      foot={(
        <>
          <Button variant={danger ? 'danger' : 'line'} busy={busy} onClick={onConfirm}>{confirmText}</Button>
          <Button block onClick={onCancel}>{cancelText}</Button>
        </>
      )}>
      {text && <p className="sheet-text">{text}</p>}
      {children}
    </Sheet>
  );
}
