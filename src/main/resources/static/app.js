import { csrfHeader, detailOf, send } from './api.js';

const MB = 1024 * 1024;
const MAX_FILE = 50 * MB;
const KINDS = {
  video: ['mp4', 'mov', 'mkv', 'webm', 'avi'],
  photo: ['jpg', 'jpeg', 'png', 'gif', 'webp', 'heic', 'svg'],
  doc: ['pdf', 'doc', 'docx', 'xls', 'xlsx', 'ppt', 'pptx', 'odt', 'txt', 'md', 'csv'],
};

const $ = (id) => document.getElementById(id);
let page = 0;

function formatSize(bytes) {
  const round = (value) => Number(value.toFixed(1));
  if (bytes >= 1024 * MB) return `${round(bytes / 1024 / MB)} GB`;
  if (bytes >= MB / 10) return `${round(bytes / MB)} MB`;
  return bytes >= 1024 ? `${Math.round(bytes / 1024)} KB` : `${bytes} B`;
}

function show(message) {
  $('message').firstElementChild.textContent = message;
  $('message').hidden = !message;
}

const toLogin = () => location.replace('login.html');

/** Runs an action and shows a message if the server can't be reached. */
const guarded = (action) => async (...args) => {
  try {
    await action(...args);
  } catch {
    show('Could not reach the server.');
  }
};

const load = guarded(async () => {
  const response = await fetch(`api/files?page=${page}&size=20`);
  if (response.status === 401) return toLogin();
  if (!response.ok) return show('Could not load your files.');
  const list = await response.json();
  if (page > 0 && list.files.length === 0) {
    page = Math.max(0, list.totalPages - 1);
    return load();
  }
  $('user').textContent = list.email;
  $('usage').textContent = `${formatSize(list.usedBytes)} of ${formatSize(list.quotaBytes)} used`;
  $('meter').style.width = `${list.quotaBytes ? (list.usedBytes / list.quotaBytes) * 100 : 100}%`;
  $('rows').replaceChildren(...list.files.map(rowFor));
  $('table').hidden = list.totalFiles === 0;
  $('empty').hidden = list.totalFiles > 0;
  $('pager').hidden = list.totalFiles === 0;
  $('count').textContent = list.totalFiles === 1 ? '1 file' : `${list.totalFiles} files`;
  $('previous').disabled = page === 0;
  $('next').disabled = page + 1 >= list.totalPages;
});

function rowFor(file) {
  const row = $('row').content.cloneNode(true).firstElementChild;
  const find = (selector) => row.querySelector(selector);
  const extension = file.name.includes('.') ? file.name.split('.').pop().toLowerCase() : 'file';
  const date = new Date(file.createdAt).toLocaleDateString(undefined, { dateStyle: 'medium' });

  // textContent, never innerHTML: a file name can contain anything.
  find('.names b').textContent = file.name;
  find('.names small').textContent = `${formatSize(file.size)}, ${date}`;
  find('td.size').textContent = formatSize(file.size);
  find('td.date').textContent = date;
  find('.chip').textContent = extension.slice(0, 4).toUpperCase();
  find('.chip').classList.add(Object.keys(KINDS).find((kind) => KINDS[kind].includes(extension)) || 'other');
  find('a').href = `api/files/${file.id}/content`;
  find('a').setAttribute('aria-label', `Download ${file.name}`);
  find('.ask').setAttribute('aria-label', `Delete ${file.name}`);

  const confirming = (on) => {
    find('.idle').hidden = on;
    find('.confirm').hidden = !on;
    find(on ? '.cancel' : '.ask').focus();
  };
  find('.ask').addEventListener('click', () => confirming(true));
  find('.cancel').addEventListener('click', () => confirming(false));
  find('.delete').addEventListener('click', guarded(async () => {
    const response = await send('DELETE', `api/files/${file.id}`);
    if (response.status === 401) return toLogin();
    show(response.ok ? `${file.name} was deleted.` : detailOf(await response.text(), 'Could not delete the file.'));
    await load();
  }));
  return row;
}

/** Uses XMLHttpRequest because fetch can't report upload progress. Resolves to an error message, or ''. */
function upload(file) {
  if (file.size > MAX_FILE) return Promise.resolve(`${file.name} is over the 50 MB limit.`);
  const box = $('progress').content.cloneNode(true).firstElementChild;
  box.querySelector('b').textContent = file.name;
  $('uploads').append(box);
  return new Promise((resolve) => {
    const request = new XMLHttpRequest();
    request.open('POST', 'api/files');
    Object.entries(csrfHeader()).forEach(([name, value]) => request.setRequestHeader(name, value));
    request.upload.addEventListener('progress', (event) => {
      const percent = Math.round((event.loaded / event.total) * 100);
      box.querySelector('progress').value = percent;
      box.querySelector('span').textContent = `${percent}%`;
    });
    request.addEventListener('loadend', () => {
      box.remove();
      if (request.status === 401) toLogin();
      if (request.status === 201) resolve('');
      else resolve(`${file.name}: ${detailOf(request.responseText, 'the upload failed.')}`);
    });
    const body = new FormData();
    body.append('file', file);
    request.send(body);
  });
}

async function uploadAll(files) {
  show('');
  const errors = [];
  for (const file of files) {
    const error = await upload(file);
    if (error) errors.push(error);
  }
  page = 0;
  await load();
  show(errors.join(' '));
}

$('upload').addEventListener('click', () => $('picker').click());
$('picker').addEventListener('change', () => {
  const files = [...$('picker').files];
  $('picker').value = '';
  uploadAll(files);
});
document.addEventListener('dragover', (event) => {
  event.preventDefault();
  document.body.classList.add('dragging');
});
document.addEventListener('dragleave', (event) => {
  if (!event.relatedTarget) document.body.classList.remove('dragging');
});
document.addEventListener('drop', (event) => {
  event.preventDefault();
  document.body.classList.remove('dragging');
  uploadAll([...event.dataTransfer.files]);
});
$('message').querySelector('button').addEventListener('click', () => show(''));
$('previous').addEventListener('click', () => { page -= 1; load(); });
$('next').addEventListener('click', () => { page += 1; load(); });
$('logout').addEventListener('click', guarded(async () => {
  await send('POST', 'api/auth/logout');
  toLogin();
}));

load();
