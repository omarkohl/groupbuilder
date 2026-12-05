import js from '@eslint/js';
import html from 'eslint-plugin-html';
import globals from 'globals';
import tseslint from 'typescript-eslint';

// The pages use their own top-level "event" variable. The old window.event global must not hide a missing one.
const browser = Object.fromEntries(Object.entries(globals.browser).filter(([name]) => name !== 'event'));

export default [
	{ignores: ['target/', 'data/', '**/node_modules/', 'e2e/test-results/', 'e2e/playwright-report/']},
	js.configs.recommended,
	{
		// The pages: plain scripts in the browser, no build step.
		files: ['src/main/resources/web/**/*.{js,html}'],
		plugins: {html},
		languageOptions: {
			sourceType: 'script',
			globals: {...browser, GB: 'readonly', GB_DE: 'readonly'},
		},
		rules: {
			// app.js and de.js define GB and GB_DE, which the other scripts use.
			'no-unused-vars': ['error', {varsIgnorePattern: '^(GB|GB_DE)$'}],
			'no-redeclare': ['error', {builtinGlobals: false}],
		},
	},
	...tseslint.configs.recommended.map(config => ({...config, files: ['e2e/**/*.ts']})),
	{files: ['eslint.config.js'], languageOptions: {sourceType: 'module'}},
];
