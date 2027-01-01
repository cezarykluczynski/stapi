import { Injectable } from '@angular/core';

import RestClient from 'another-rest-client/dist/rest-client';

import { RestApiService } from '../rest-api/rest-api.service';

// UIDs of these come from static data, and do not start with the symbol of the entity
const UID_SYMBOLS: Record<string, string> = {
	tradingCardSet: 'TCS',
	tradingCardDeck: 'TCD'
};

@Injectable()
export class ApiBrowserApi {

	private api: RestClient;
	private apiV2: RestClient;
	private details: any;
	private restApiService: RestApiService;

	constructor(restApiService: RestApiService) {
		this.restApiService = restApiService;
		this.api = restApiService.getApi();
		this.apiV2 = restApiService.getApiV2();
		this.register();
	}

	loadDetails() {
		return (<any> this.api).common.details.get().then((response: any) => {
			response.details.sort((left: any, right: any) => {
				return left.symbol > right.symbol ? 1 : -1;
			});
			this.details = response.details;
			this.details.forEach((restEndpointDetails: any) => {
				const res: any = {};
				res[restEndpointDetails.apiEndpointSuffix] = ['search'];
				if (restEndpointDetails.version === 'v2') {
					this.apiV2.res(res);
				} else {
					this.api.res(res);
				}
			});
		});
	}

	getDetails() {
		return this.details;
	}

	search(symbol: string, phrase: string) {
		const restEndpointDetails = this.findBySymbol(symbol);
		const searchApi = this.getApi(restEndpointDetails).search;
		const promise = phrase ? searchApi.post({
			title: phrase, name: phrase
		}, 'application/x-www-form-urlencoded') : searchApi.get();
		return promise.then((response: any) => {
			return {
				page: response.page,
				content: response[this.getContentKey(response)]
			};
		});
	}

	get(symbol: string, uid: string) {
		const restEndpointDetails = this.findBySymbol(symbol);
		const api = this.getApi(restEndpointDetails);
		return api.get({uid: uid}).then((response: any) => {
			return {
				page: null,
				content: response[this.getContentKey(response)]
			};
		});
	}

	getEntityUrl(uid: string): string | null {
		const restEndpointDetails = this.findByUid(uid);
		if (!restEndpointDetails) {
			return null;
		}
		const baseUrl = this.restApiService.getBaseUrl(restEndpointDetails.fullVersion);
		return `${baseUrl}/${restEndpointDetails.apiEndpointSuffix}?uid=${uid}&pretty`;
	}

	private register() {
		this.api.res('common').res('details');
	}

	private findBySymbol(symbol: string) {
		for (let i = 0; i < this.details.length; i++) {
			const url = this.details[i];
			if (url.symbol === symbol) {
				return url;
			}
		}
	}

	private findByUid(uid: string) {
		// symbol, then wiki symbol, which trading cards do not have, then number
		return this.details.find((restEndpointDetails: any) => {
			const symbol = UID_SYMBOLS[restEndpointDetails.apiEndpointSuffix] || restEndpointDetails.symbol;
			return new RegExp(`^${symbol}(MA|MB)?\\d+$`).test(uid);
		});
	}

	private getContentKey(response: any) {
		for (const key in response) {
			if (key !== 'page' && key !== 'sort') {
				return key;
			}
		}

		return Object.keys(response)[0];
	}

	private getApi(restEndpointDetails: any) {
		const serviceName = restEndpointDetails.apiEndpointSuffix;
		const api: any = restEndpointDetails.version === 'v2' ? this.apiV2 : this.api;
		return api[serviceName];
	}

}
