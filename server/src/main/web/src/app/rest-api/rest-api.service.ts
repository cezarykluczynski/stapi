import { Injectable } from '@angular/core';
import RestClient from 'another-rest-client/dist/rest-client';

import { RestClientFactoryService } from './rest-client-factory.service';

@Injectable()
export class RestApiService {

	private api: RestClient;
	private apiV2: RestClient;
	private prefix: string;

	constructor(restClientFactoryService: RestClientFactoryService) {
		this.prefix = location.href.includes('localhost:4200') ? 'http://localhost:8686' : '';
		this.api = this.wrap(restClientFactoryService.createRestClient(this.getBaseUrl('v1')));
		this.apiV2 = this.wrap(restClientFactoryService.createRestClient(this.getBaseUrl('v2')));
	}

	public getApi(): RestClient {
		return this.api;
	}

	public getApiV2(): RestClient {
		return this.apiV2;
	}

	public getBaseUrl(version: string): string {
		return `${this.prefix}/api/${version}/rest`;
	}

	private wrap(restClient: RestClient): RestClient {
		restClient.on('request', (xhr: any) => {
			xhr.setRequestHeader('X-Api-Browser', 'true')
		}, null);
		return restClient;
	}

}
