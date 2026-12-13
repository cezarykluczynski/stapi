// @ts-check
const { defineConfig } = require('eslint/config');
const eslint = require('@eslint/js');
const tseslint = require('typescript-eslint');
const angular = require('angular-eslint');

module.exports = defineConfig([
	{
		ignores: ['projects/**/*']
	},
	{
		files: ['**/*.ts'],
		extends: [
			eslint.configs.recommended,
			tseslint.configs.recommended,
			angular.configs.tsRecommended
		],
		processor: angular.processInlineTemplates,
		rules: {
			'@typescript-eslint/no-empty-function': 'warn',
			'@typescript-eslint/no-explicit-any': 'off',
			// TODO: migrate to standalone components, inject() and OnPush change detection, then enable these
			'@angular-eslint/prefer-standalone': 'off',
			'@angular-eslint/prefer-inject': 'off',
			'@angular-eslint/prefer-on-push-component-change-detection': 'off',
			'@angular-eslint/directive-selector': [
				'error',
				{
					type: 'attribute',
					prefix: 'app',
					style: 'camelCase'
				}
			],
			'@angular-eslint/component-selector': [
				'error',
				{
					type: 'element',
					prefix: 'app',
					style: 'kebab-case'
				}
			]
		}
	},
	{
		files: ['**/*.html'],
		extends: [
			angular.configs.templateRecommended
		],
		rules: {}
	}
]);
