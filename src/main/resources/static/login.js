import { detailOf, send } from './api.js';

const $ = (id) => document.getElementById(id);
let creating = false;

function show(message) {
  $('message').textContent = message;
  $('message').hidden = !message;
}

$('switch').addEventListener('click', () => {
  creating = !creating;
  const name = creating ? 'Create account' : 'Sign in';
  $('title').textContent = name;
  $('submit').textContent = name;
  $('question').textContent = creating ? 'Already have an account?' : 'No account yet?';
  $('switch').textContent = creating ? 'Sign in' : 'Create account';
  $('hint').hidden = !creating;
  $('password').autocomplete = creating ? 'new-password' : 'current-password';
  $('password').minLength = creating ? 12 : 0;
  show('');
});

async function register(email, password) {
  const response = await send('POST', 'api/auth/register', {
    headers: { 'Content-Type': 'application/json' },
    body: JSON.stringify({ email, password }),
  });
  return response.ok ? '' : detailOf(await response.text(), 'Could not create the account.');
}

async function login(email, password) {
  const response = await send('POST', 'api/auth/login', { body: new URLSearchParams({ email, password }) });
  if (response.ok) return '';
  if (response.status === 401) return 'Wrong email or password.';
  if (response.status === 429) return 'Too many attempts. Try again in 15 minutes.';
  return 'Could not sign in. Reload the page and try again.';
}

$('form').addEventListener('submit', async (event) => {
  event.preventDefault();
  const email = $('email').value;
  const password = $('password').value;
  $('submit').disabled = true;
  show('');
  try {
    const error = (creating && (await register(email, password))) || (await login(email, password));
    if (error) show(error);
    else location.replace('./');
  } catch {
    show('Could not reach the server.');
  } finally {
    $('submit').disabled = false;
  }
});
