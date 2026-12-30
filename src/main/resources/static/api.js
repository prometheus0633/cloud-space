/** The header Spring Security checks on every change; its value comes from a cookie the server sets. */
export function csrfHeader() {
  const token = document.cookie.split('; ').find((c) => c.startsWith('XSRF-TOKEN='));
  return { 'X-XSRF-TOKEN': token ? decodeURIComponent(token.split('=')[1]) : '' };
}

export function send(method, url, options = {}) {
  return fetch(url, { method, ...options, headers: { ...csrfHeader(), ...options.headers } });
}

/** The server's own explanation of an error, or the fallback. */
export function detailOf(text, fallback) {
  try {
    return JSON.parse(text).detail || fallback;
  } catch {
    return fallback;
  }
}
