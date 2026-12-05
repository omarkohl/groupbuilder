// Shared helpers for the participant and admin pages.
const GB = (() => {
	// ---------- Language ----------
	// English texts are the keys. German texts come from /de.js (GB_DE). Missing ones stay English.
	const LANG_KEY = 'groupbuilder-lang';
	const lang = (() => {
		const saved = localStorage.getItem(LANG_KEY);
		if (saved === 'de' || saved === 'en') return saved;
		return (navigator.language || '').toLowerCase().startsWith('de') ? 'de' : 'en';
	})();
	document.documentElement.lang = lang;

	/** Translates a text. {name} placeholders are replaced with params.name. */
	function t(text, params = {}) {
		const translated = lang === 'de' && typeof GB_DE !== 'undefined' ? (GB_DE[text] ?? text) : text;
		return translated.replace(/\{(\w+)\}/g, (m, k) => (k in params ? params[k] : m));
	}

	/** Translates static HTML: the data-i18n attribute holds the key for the content, data-i18n-<attr> for an attribute. */
	function translatePage(root = document) {
		root.querySelectorAll('[data-i18n]').forEach(el => (el.innerHTML = t(el.dataset.i18n)));
		for (const attr of ['placeholder', 'aria-label', 'title']) {
			root
				.querySelectorAll(`[data-i18n-${attr}]`)
				.forEach(el => el.setAttribute(attr, t(el.getAttribute(`data-i18n-${attr}`))));
		}
	}

	const langSwitch = () => `<div class="lang-switch" role="group" aria-label="Language / Sprache">
		${[
			['en', 'EN', 'Show the page in English'],
			['de', 'DE', 'Seite auf Deutsch zeigen'],
		]
			.map(
				([code, short, long]) =>
					`<button type="button" data-lang="${code}" aria-pressed="${lang === code}" title="${long}" aria-label="${long}">${short}</button>`,
			)
			.join('')}</div>`;

	document.addEventListener('click', e => {
		const b = e.target.closest('[data-lang]');
		if (!b || b.dataset.lang === lang) return;
		localStorage.setItem(LANG_KEY, b.dataset.lang);
		location.reload();
	});

	const esc = s =>
		String(s ?? '').replace(
			/[&<>"']/g,
			c => ({'&': '&amp;', '<': '&lt;', '>': '&gt;', '"': '&quot;', "'": '&#39;'})[c],
		);

	const hue = name => [...String(name)].reduce((h, c) => (h * 31 + c.codePointAt(0)) % 360, 7);
	const initials = name =>
		String(name)
			.trim()
			.split(/\s+/)
			.map(w => [...w][0] || '')
			.slice(0, 2)
			.join('')
			.toUpperCase();
	const avatar = (name, cls = '') =>
		`<span class="avatar ${cls}" style="--h:${hue(name)}" aria-hidden="true">${esc(initials(name))}</span>`;

	const icons = {
		search:
			'<svg width="18" height="18" viewBox="0 0 24 24" fill="none" stroke="currentColor" stroke-width="2" aria-hidden="true"><circle cx="11" cy="11" r="7"/><path d="m20 20-3.5-3.5"/></svg>',
		check:
			'<svg width="16" height="16" viewBox="0 0 24 24" fill="none" stroke="currentColor" stroke-width="3" aria-hidden="true"><path d="M5 12l5 5 9-10"/></svg>',
		x: '<svg width="16" height="16" viewBox="0 0 24 24" fill="none" stroke="currentColor" stroke-width="3" aria-hidden="true"><path d="M6 6l12 12M18 6 6 18"/></svg>',
		globe:
			'<svg width="13" height="13" viewBox="0 0 24 24" fill="none" stroke="currentColor" stroke-width="2" aria-hidden="true"><circle cx="12" cy="12" r="9"/><path d="M3 12h18M12 3a14 14 0 0 1 0 18M12 3a14 14 0 0 0 0 18"/></svg>',
		pin: '<svg width="13" height="13" viewBox="0 0 24 24" fill="none" stroke="currentColor" stroke-width="2.4" aria-hidden="true"><path d="M12 21s-7-6.2-7-12a7 7 0 0 1 14 0c0 5.8-7 12-7 12z"/><circle cx="12" cy="9" r="2.5"/></svg>',
		dots: '<svg width="20" height="20" viewBox="0 0 24 24" fill="currentColor" aria-hidden="true"><circle cx="5" cy="12" r="2"/><circle cx="12" cy="12" r="2"/><circle cx="19" cy="12" r="2"/></svg>',
	};

	const searchBox = (id, placeholder) =>
		`<label class="search">${icons.search}<input class="input" type="search" id="${id}" placeholder="${esc(placeholder)}" aria-label="${esc(placeholder)}" autocomplete="off"></label>`;

	/** The join code of the event, if this browser knows it. */
	const CODE_KEY = 'groupbuilder-code';

	/** The participant link. If the event has a join code, the link contains it, so that people need not type it. */
	const joinLink = (event, code) => `${baseUrl(event)}/${code ? `?code=${encodeURIComponent(code)}` : ''}`;

	// ---------- Time ----------
	// Countdowns use the server clock. The offset corrects a wrong clock on this device.
	let clockOffset = 0;
	const serverNow = () => Date.now() + clockOffset;

	/** State of a round timer now: remaining milliseconds, display text, and the local end time. */
	function timerView(timer) {
		const remaining = timer.running ? Math.max(0, timer.endsAt - serverNow()) : timer.remainingMillis;
		const seconds = Math.ceil(remaining / 1000);
		const h = Math.floor(seconds / 3600),
			m = Math.floor(seconds / 60) % 60,
			sec = seconds % 60;
		const pad = n => String(n).padStart(2, '0');
		return {
			remaining,
			over: remaining <= 0,
			text: h ? `${h}:${pad(m)}:${pad(sec)}` : `${m}:${pad(sec)}`,
			endsAt: new Date(Date.now() + remaining).toLocaleTimeString(lang, {hour: '2-digit', minute: '2-digit'}),
		};
	}

	/** Short status of a timer, for example "Ends at 15:30." */
	function timerNote(timer, view = timerView(timer)) {
		if (view.over) return t('Time is up. Please come back.');
		return timer.running ? t('Ends at {time}.', {time: view.endsAt}) : t('Paused');
	}

	async function api(method, path, body, headers = {}) {
		const res = await fetch(path, {
			method,
			headers: {
				'Content-Type': 'application/json',
				'X-Lang': lang,
				'X-Join-Code': localStorage.getItem(CODE_KEY) || '',
				...headers,
			},
			body: body === undefined ? undefined : JSON.stringify(body),
		});
		const serverTime = Number(res.headers.get('X-Server-Time'));
		if (serverTime) clockOffset = serverTime - Date.now();
		const data = await res.json().catch(() => ({}));
		if (!res.ok) {
			const error = new Error(data.error || data.title || t('Something went wrong ({status}).', {status: res.status}));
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
	function ask({title, text = '', confirm = t('OK'), cancel = t('Cancel'), danger = false, input, check}) {
		let dialog = document.getElementById('gb-dialog');
		if (!dialog) {
			dialog = document.createElement('dialog');
			dialog.id = 'gb-dialog';
			document.body.append(dialog);
		}
		dialog.innerHTML = `<form>
			<h2>${esc(title)}</h2>
			${text ? `<p class="text">${esc(text)}</p>` : ''}
			${
				input
					? `<label class="field"><span>${esc(input.label)}</span>${
							input.multiline
								? `<textarea class="input" name="value">${esc(input.value || '')}</textarea>`
								: `<input class="input" name="value" value="${esc(input.value || '')}" maxlength="60" autocomplete="off">`
						}</label>`
					: ''
			}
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
		toast(t('Link copied'));
	}

	const GROUP_LANGUAGES = {
		GERMAN: ['German', ''],
		ENGLISH: ['English', ''],
		ANY: ['German or English', ''],
		MIXED: ['Mixed languages', ' warn'],
		// Keys for the translation test: t('German') t('English') t('German or English') t('Mixed languages')
	};
	/** Badge with the language of a group. */
	const groupLanguage = language => {
		const [label, cls] = GROUP_LANGUAGES[language] || GROUP_LANGUAGES.ANY;
		return `<span class="pill lang${cls}" title="${t('Language of the group')}">${icons.globe}${t(label)}</span>`;
	};

	/** The address that other people use. The admin sets it, because "localhost" does not work for them. */
	const baseUrl = event => event?.baseUrl || location.origin;
	const isLocal = () => ['localhost', '127.0.0.1', '[::1]'].includes(location.hostname);

	/** Badges for the place and the language of a group. */
	const groupBadges = (language, location) =>
		(location ? `<span class="pill loc" title="${t('Place')}">${icons.pin}${esc(location)}</span>` : '') +
		groupLanguage(language);

	/**
	 * Puts the text into the element and makes web addresses (https://…, http://…, www.…) into links. Builds DOM
	 * nodes, not HTML, so the text cannot inject anything.
	 */
	function linkify(el, text) {
		el.replaceChildren();
		let last = 0;
		for (const m of (text ?? '').matchAll(/\b(?:https?:\/\/|www\.)[^\s<>"]+/gi)) {
			let url = m[0];
			// Punctuation at the end belongs to the sentence. A ")" stays only if it closes a "(" of the address.
			const unbalanced = u => u.split(')').length > u.split('(').length;
			while (/[.,;:!?'"»”’\]]$/.test(url) || (url.endsWith(')') && unbalanced(url))) url = url.slice(0, -1);
			el.append(text.slice(last, m.index));
			const a = document.createElement('a');
			a.href = /^www\./i.test(url) ? `https://${url}` : url;
			a.textContent = url;
			a.target = '_blank';
			a.rel = 'noopener noreferrer';
			el.append(a);
			last = m.index + url.length;
		}
		el.append(text.slice(last));
	}

	// Names in alphabetical order, so that people find them quickly. Case and accents do not count: "ana" and
	// "Ärne" are next to "Anna".
	const collator = new Intl.Collator(lang, {sensitivity: 'base', numeric: true});
	const byName = (a, b) => collator.compare(a.name, b.name);

	/**
	 * Sorts the people and the group members by name, in place, and returns the data. Works for /api/event and for
	 * /api/admin/state, where members are ids.
	 */
	function sortNames(data) {
		if (!data) return data;
		data.participants?.sort(byName);
		data.results?.forEach(round => round.forEach(g => g.members.sort(byName)));
		const names = new Map((data.participants ?? []).map(p => [p.id, p.name]));
		const byId = (a, b) => collator.compare(names.get(a) ?? '', names.get(b) ?? '');
		[...(data.rounds ?? []), data.proposal].forEach(round => round?.groups?.forEach(g => g.members.sort(byId)));
		return data;
	}

	const letter = i => String.fromCharCode(65 + i);
	const matches = (name, query) => name.toLowerCase().includes(query.trim().toLowerCase());

	return {
		CODE_KEY,
		joinLink,
		timerView,
		timerNote,
		t,
		lang,
		translatePage,
		langSwitch,
		esc,
		linkify,
		sortNames,
		avatar,
		icons,
		searchBox,
		api,
		toast,
		ask,
		copy,
		letter,
		matches,
		groupLanguage,
		groupBadges,
		baseUrl,
		isLocal,
	};
})();
