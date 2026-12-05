// Shared helpers for the participant and admin pages.
const GB = (() => {
	const esc = s => String(s ?? '').replace(/[&<>"']/g, c =>
		({'&': '&amp;', '<': '&lt;', '>': '&gt;', '"': '&quot;', "'": '&#39;'}[c]));

	const hue = name => [...String(name)].reduce((h, c) => (h * 31 + c.codePointAt(0)) % 360, 7);
	const initials = name => String(name).trim().split(/\s+/).map(w => [...w][0] || '').slice(0, 2).join('').toUpperCase();
	const avatar = (name, cls = '') =>
		`<span class="avatar ${cls}" style="--h:${hue(name)}" aria-hidden="true">${esc(initials(name))}</span>`;

	const icons = {
		search: '<svg width="18" height="18" viewBox="0 0 24 24" fill="none" stroke="currentColor" stroke-width="2" aria-hidden="true"><circle cx="11" cy="11" r="7"/><path d="m20 20-3.5-3.5"/></svg>',
		check: '<svg width="16" height="16" viewBox="0 0 24 24" fill="none" stroke="currentColor" stroke-width="3" aria-hidden="true"><path d="M5 12l5 5 9-10"/></svg>',
		x: '<svg width="16" height="16" viewBox="0 0 24 24" fill="none" stroke="currentColor" stroke-width="3" aria-hidden="true"><path d="M6 6l12 12M18 6 6 18"/></svg>',
		globe: '<svg width="13" height="13" viewBox="0 0 24 24" fill="none" stroke="currentColor" stroke-width="2" aria-hidden="true"><circle cx="12" cy="12" r="9"/><path d="M3 12h18M12 3a14 14 0 0 1 0 18M12 3a14 14 0 0 0 0 18"/></svg>',
		pin: '<svg width="13" height="13" viewBox="0 0 24 24" fill="none" stroke="currentColor" stroke-width="2.4" aria-hidden="true"><path d="M12 21s-7-6.2-7-12a7 7 0 0 1 14 0c0 5.8-7 12-7 12z"/><circle cx="12" cy="9" r="2.5"/></svg>',
		dots: '<svg width="20" height="20" viewBox="0 0 24 24" fill="currentColor" aria-hidden="true"><circle cx="5" cy="12" r="2"/><circle cx="12" cy="12" r="2"/><circle cx="19" cy="12" r="2"/></svg>',
	};

	const searchBox = (id, placeholder) =>
		`<label class="search">${icons.search}<input class="input" type="search" id="${id}" placeholder="${esc(placeholder)}" aria-label="${esc(placeholder)}" autocomplete="off"></label>`;

	async function api(method, path, body, headers = {}) {
		const res = await fetch(path, {
			method,
			headers: {'Content-Type': 'application/json', ...headers},
			body: body === undefined ? undefined : JSON.stringify(body),
		});
		const data = await res.json().catch(() => ({}));
		if (!res.ok) {
			const error = new Error(data.error || data.title || `Something went wrong (${res.status}).`);
			error.status = res.status;
			throw error;
		}
		return data;
	}

	let toastTimer;
	function toast(text, bad = false) {
		let el = document.getElementById('gb-toast');
		if (!el) {
			el = document.createElement('div');
			el.id = 'gb-toast';
			el.setAttribute('role', 'status');
			el.setAttribute('aria-live', 'polite');
			document.body.append(el);
		}
		el.textContent = text;
		el.className = 'toast show' + (bad ? ' bad' : '');
		clearTimeout(toastTimer);
		toastTimer = setTimeout(() => el.classList.remove('show'), bad ? 5000 : 2500);
	}

	/** Shows a dialog. Resolves to false (cancel) or {value, checked}. */
	function ask({title, text = '', confirm = 'OK', cancel = 'Cancel', danger = false, input, check}) {
		let dialog = document.getElementById('gb-dialog');
		if (!dialog) {
			dialog = document.createElement('dialog');
			dialog.id = 'gb-dialog';
			document.body.append(dialog);
		}
		dialog.innerHTML = `<form>
			<h2>${esc(title)}</h2>
			${text ? `<p class="text">${esc(text)}</p>` : ''}
			${input ? `<label class="field"><span>${esc(input.label)}</span>${input.multiline
				? `<textarea class="input" name="value">${esc(input.value || '')}</textarea>`
				: `<input class="input" name="value" value="${esc(input.value || '')}" maxlength="60" autocomplete="off">`}</label>` : ''}
			${check ? `<label class="check"><input type="checkbox" name="check"${check.checked ? ' checked' : ''}> <span>${esc(check.label)}</span></label>` : ''}
			<div class="btn-row">
				<button type="button" class="btn secondary" data-cancel>${esc(cancel)}</button>
				<button type="submit" class="btn${danger ? ' danger' : ''}">${esc(confirm)}</button>
			</div></form>`;
		return new Promise(resolve => {
			const form = dialog.querySelector('form');
			let result = false;
			form.addEventListener('submit', e => {
				e.preventDefault();
				result = {value: form.value?.value?.trim() ?? '', checked: form.check?.checked ?? false};
				dialog.close();
			});
			dialog.querySelector('[data-cancel]').addEventListener('click', () => dialog.close());
			dialog.addEventListener('close', () => resolve(result), {once: true});
			dialog.showModal();
			(form.value || form.querySelector('button[type=submit]')).focus();
		});
	}

	async function copy(text) {
		try {
			await navigator.clipboard.writeText(text);
		} catch {
			// Fallback for plain HTTP, where the clipboard API is not available.
			const area = Object.assign(document.createElement('textarea'), {value: text});
			area.style.position = 'fixed';
			area.style.opacity = '0';
			document.body.append(area);
			area.select();
			document.execCommand('copy');
			area.remove();
		}
		toast('Link copied');
	}

	const GROUP_LANGUAGES = {
		GERMAN: ['German', ''], ENGLISH: ['English', ''], ANY: ['German or English', ''], MIXED: ['Mixed languages', ' warn'],
	};
	/** Badge with the language of a group. */
	const groupLanguage = language => {
		const [label, cls] = GROUP_LANGUAGES[language] || GROUP_LANGUAGES.ANY;
		return `<span class="pill lang${cls}" title="Language of the group">${icons.globe}${label}</span>`;
	};

	/** The address that other people use. The admin sets it, because "localhost" does not work for them. */
	const baseUrl = event => event?.baseUrl || location.origin;
	const isLocal = () => ['localhost', '127.0.0.1', '[::1]'].includes(location.hostname);

	/** Badges for the place and the language of a group. */
	const groupBadges = (language, location) =>
		(location ? `<span class="pill loc" title="Place">${icons.pin}${esc(location)}</span>` : '') + groupLanguage(language);

	const letter = i => String.fromCharCode(65 + i);
	const matches = (name, query) => name.toLowerCase().includes(query.trim().toLowerCase());

	return {esc, avatar, icons, searchBox, api, toast, ask, copy, letter, matches, groupLanguage, groupBadges, baseUrl, isLocal};
})();
