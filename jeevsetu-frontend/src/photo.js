// Photo helpers: make a phone photo small (max 1000 px JPEG) before it is uploaded.
// A small photo uploads fast on mobile data and stays far below the 5 MB limit.

// File from the gallery -> small JPEG Blob
export function shrinkImage(file, max = 1000, quality = 0.75) {
  return new Promise((resolve, reject) => {
    const url = URL.createObjectURL(file);
    const img = new Image();
    img.onload = () => {
      const scale = Math.min(1, max / Math.max(img.width, img.height));
      const canvas = document.createElement('canvas');
      canvas.width = Math.round(img.width * scale);
      canvas.height = Math.round(img.height * scale);
      canvas.getContext('2d').drawImage(img, 0, 0, canvas.width, canvas.height);
      URL.revokeObjectURL(url);
      canvas.toBlob((blob) => (blob ? resolve(blob) : reject(new Error('bad image'))), 'image/jpeg', quality);
    };
    img.onerror = () => {
      URL.revokeObjectURL(url);
      reject(new Error('bad image'));
    };
    img.src = url;
  });
}

// The in-app camera gives a "data:image/jpeg;base64,..." text -> Blob for uploading
export function dataUrlToBlob(dataUrl) {
  const [head, base64] = dataUrl.split(',');
  const type = head.split(':')[1].split(';')[0];
  const bytes = atob(base64);
  const arr = new Uint8Array(bytes.length);
  for (let i = 0; i < bytes.length; i++) arr[i] = bytes.charCodeAt(i);
  return new Blob([arr], { type });
}
