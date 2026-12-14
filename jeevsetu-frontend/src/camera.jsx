// In-app camera: a live camera view with a capture button.
// Uses the browser's camera (getUserMedia). It works on localhost and https.
// If the camera can't be used (blocked, missing, or the page is on plain http),
// the person can still choose a photo from the gallery.
import { useCallback, useEffect, useRef, useState } from 'react';
import { Layer, Icon } from './ui.jsx';

// Can this page open the camera itself?
export const cameraWorks = () =>
  typeof window !== 'undefined' && window.isSecureContext && !!navigator.mediaDevices?.getUserMedia;

function errorText(e) {
  switch (e?.name) {
    case 'NotAllowedError':
    case 'SecurityError':
      return 'Camera permission is blocked. Click the camera icon in the address bar, choose Allow, then try again. Or pick a photo from the gallery.';
    case 'NotFoundError':
    case 'OverconstrainedError':
      return 'No camera was found on this device. Pick a photo from the gallery instead.';
    case 'NotReadableError':
      return 'Another app (Zoom, Teams, Meet…) is using the camera. Close it and try again.';
    default:
      return 'Could not start the camera. Pick a photo from the gallery instead.';
  }
}

export function Camera({ open, onClose, onShot, onGallery, max = 1000 }) {
  const videoRef = useRef(null);
  const streamRef = useRef(null);
  const [facing, setFacing] = useState('environment'); // back camera on phones
  const [canFlip, setCanFlip] = useState(false);
  const [ready, setReady] = useState(false);
  const [err, setErr] = useState('');
  const [flash, setFlash] = useState(false);

  const stop = useCallback(() => {
    streamRef.current?.getTracks().forEach((t) => t.stop());
    streamRef.current = null;
  }, []);

  // Start (or restart) the camera whenever it opens or the person flips it.
  useEffect(() => {
    if (!open) return undefined;
    let cancelled = false;
    setReady(false);
    setErr('');
    (async () => {
      try {
        const stream = await navigator.mediaDevices.getUserMedia({
          video: { facingMode: { ideal: facing }, width: { ideal: 1280 }, height: { ideal: 960 } },
          audio: false,
        });
        if (cancelled) {
          stream.getTracks().forEach((t) => t.stop());
          return;
        }
        stop();
        streamRef.current = stream;
        const v = videoRef.current;
        if (v) {
          v.srcObject = stream;
          await v.play().catch(() => {});
        }
        const cams = (await navigator.mediaDevices.enumerateDevices()).filter((d) => d.kind === 'videoinput');
        if (!cancelled) setCanFlip(cams.length > 1);
      } catch (e) {
        if (!cancelled) setErr(errorText(e));
      }
    })();
    return () => {
      cancelled = true;
      stop();
    };
  }, [open, facing, stop]);

  useEffect(() => {
    if (!open) return undefined;
    const onKey = (e) => { if (e.key === 'Escape') onClose(); };
    window.addEventListener('keydown', onKey);
    return () => window.removeEventListener('keydown', onKey);
  }, [open, onClose]);

  // Take the picture: copy the current video frame onto a canvas and save it as a JPEG.
  const shoot = () => {
    const v = videoRef.current;
    if (!v || !v.videoWidth) return;
    const s = Math.min(1, max / Math.max(v.videoWidth, v.videoHeight));
    const cv = document.createElement('canvas');
    cv.width = Math.round(v.videoWidth * s);
    cv.height = Math.round(v.videoHeight * s);
    cv.getContext('2d').drawImage(v, 0, 0, cv.width, cv.height);
    setFlash(true);
    const url = cv.toDataURL('image/jpeg', 0.72);
    setTimeout(() => {
      setFlash(false);
      stop();
      onShot(url);
    }, 160);
  };

  if (!open) return null;
  return (
    <Layer>
      <div className="cam" role="dialog" aria-modal="true" aria-label="Camera">
        <div className="cam-top">
          <button type="button" className="cam-icon" aria-label="Close camera" onClick={onClose}><Icon name="close" /></button>
          <span className="cam-title">Take a photo</span>
          {canFlip && !err ? (
            <button type="button" className="cam-icon" aria-label="Switch camera"
              onClick={() => setFacing((f) => (f === 'environment' ? 'user' : 'environment'))}><Icon name="swap" /></button>
          ) : <span className="cam-icon" aria-hidden="true" />}
        </div>

        <div className="cam-view">
          {err ? (
            <div className="cam-err">
              <Icon name="camera" size={40} />
              <p>{err}</p>
            </div>
          ) : (
            <>
              <video ref={videoRef} playsInline muted onLoadedData={() => setReady(true)} />
              {!ready && <p className="cam-wait">Starting camera…</p>}
              {flash && <div className="cam-flash" />}
            </>
          )}
        </div>

        <div className="cam-bottom">
          {err ? <span className="cam-side" aria-hidden="true" /> : (
            <button type="button" className="cam-side" onClick={() => { stop(); onGallery(); }}>Gallery</button>
          )}
          {err ? (
            <button type="button" className="b b-primary" onClick={() => { stop(); onGallery(); }}>Choose a photo</button>
          ) : (
            <button type="button" className="cam-shutter" aria-label="Take photo" disabled={!ready} onClick={shoot}><span /></button>
          )}
          <span className="cam-side" aria-hidden="true" />
        </div>
      </div>
    </Layer>
  );
}
