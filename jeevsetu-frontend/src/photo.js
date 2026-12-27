// Photo helpers: make a phone photo small (max 1000 px JPEG) before it is uploaded.
// A small photo uploads fast on mobile data and stays below the server's limit (5 MB; 600 KB on the demo).

// The demo server takes photos up to 600 KB. A 1000 px JPEG is nearly always 100-300 KB, but a very
// detailed picture (leaves, gravel) can be more. So a result above 450 KB is made again a little
// smaller and softer, until it fits: 1000 px -> 900 -> 800 ... (it always fits long before 400 px).
export const PHOTO_MAX_BYTES = 450 * 1024;
export async function shrinkImage(file, max = 1000, quality = 0.75) {
  let blob = await shrinkOnce(file, max, quality);
  for (let size = Math.min(max, 900), q = 0.65; blob.size > PHOTO_MAX_BYTES && size >= 400; size -= 100, q = Math.max(0.5, q - 0.05)) {
    blob = await shrinkOnce(file, size, q);
  }
  return blob;
}
// A photo from the in-app camera (already 1000 px): made smaller only when it is above the limit
export const fitPhoto = (blob) => (blob.size > PHOTO_MAX_BYTES ? shrinkImage(blob, 900, 0.65) : Promise.resolve(blob));

// File or Blob -> JPEG Blob, the longest side at most max pixels
function shrinkOnce(file, max, quality) {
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
