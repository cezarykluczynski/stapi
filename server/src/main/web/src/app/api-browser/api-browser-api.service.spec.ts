import { TestBed, inject, waitForAsync } from '@angular/core/testing';

import { RestApiService } from '../rest-api/rest-api.service';
import { ApiBrowserApi } from './api-browser-api.service';

class RestClientMock {
	public res: any;
	public common: any;
	public performer: any;
}

class RestClientV2Mock {
	public res: any;
	public book: any;
}

class RestApiServiceMock {
	public getApi(): any {}
	public getApiV2(): any {}
	public getBaseUrl(version: string): string {
		return `/api/${version}/rest`;
	}
}

describe('ApiBrowserApi', () => {
	let restClientMock: RestClientMock;
	let restClientV2Mock: RestClientV2Mock;
	let restApiServiceMock: RestApiServiceMock;
	let res: any;
	let resV2: any;

	beforeEach(() => {
		restClientMock = new RestClientMock();
		restClientV2Mock = new RestClientV2Mock();
		restApiServiceMock = new RestApiServiceMock();
		spyOn(restApiServiceMock, 'getApi').and.returnValue(restClientMock);
		spyOn(restApiServiceMock, 'getApiV2').and.returnValue(restClientV2Mock);
		res = jasmine.createSpy('res').and.callFake(() => {
			return { res };
		});
		resV2 = jasmine.createSpy('resV2').and.callFake(() => {
			return { resV2 };
		});
		restClientMock.res = res;
		restClientV2Mock.res = resV2;

		TestBed.configureTestingModule({
			providers: [
				{
					provide: ApiBrowserApi,
					useClass: ApiBrowserApi
				},
				{
					provide: RestApiService,
					useValue: restApiServiceMock
				}
			]
		});
	});

	it('is created', inject([ApiBrowserApi], (apiBrowserApi: ApiBrowserApi) => {
		expect(apiBrowserApi).toBeTruthy();

		expect(res.calls.count()).toBe(2);
		expect(res.calls.argsFor(0)).toEqual(['common']);
		expect(res.calls.argsFor(1)).toEqual(['details']);
	}));

	describe('after initialization', () => {
		let detailsPromise;
		const performerPage = {};
		const performerContent = {};
		const bookPage = {};
		const bookContent = {};

		beforeEach(() => {
			detailsPromise = () => {
				return Promise.resolve({
					details: [{
						apiEndpointSuffix: 'performer',
						symbol: 'PE',
						version: 'v1',
						fullVersion: 'v3'
					}, {
						apiEndpointSuffix: 'book',
						symbol: 'BO',
						version: 'v2',
						fullVersion: 'v2'
					}, {
						apiEndpointSuffix: 'astronomicalObject',
						symbol: 'AS',
						version: 'v2',
						fullVersion: 'v2'
					}, {
						apiEndpointSuffix: 'tradingCard',
						symbol: 'TC',
						version: 'v1',
						fullVersion: 'v1'
					}, {
						apiEndpointSuffix: 'tradingCardSet',
						symbol: 'TS',
						version: 'v1',
						fullVersion: 'v1'
					}, {
						apiEndpointSuffix: 'tradingCardDeck',
						symbol: 'TR',
						version: 'v1',
						fullVersion: 'v1'
					}]
				});
			};

			restClientMock.common = {
				details: { get: detailsPromise }
			};
			restClientMock.performer = {
				search: {
					post: () => {
						return Promise.resolve({
							page: performerPage,
							performer: performerContent
						});
					},
					get: () => {
						return Promise.resolve({
							page: performerPage,
							performer: performerContent
						});
					}
				},
				get: () => {
					return Promise.resolve({
						performer: performerContent
					});
				}
			};
			restClientV2Mock.book = {
				search: {
					post: () => {
						return Promise.resolve({
							page: bookPage,
							book: bookContent
						});
					},
					get: () => {
						return Promise.resolve({
							page: bookPage,
							book: bookContent
						});
					}
				},
				get: () => {
					return Promise.resolve({
						book: bookContent
					});
				}
			};

			spyOn(restClientMock.performer.search, 'post').and.callThrough();
			spyOn(restClientMock.performer.search, 'get').and.callThrough();
			spyOn(restClientMock.performer, 'get').and.callThrough();
			spyOn(restClientV2Mock.book.search, 'post').and.callThrough();
			spyOn(restClientV2Mock.book.search, 'get').and.callThrough();
			spyOn(restClientV2Mock.book, 'get').and.callThrough();
		});

		it('does not throw error', inject([ApiBrowserApi], (apiBrowserApi: ApiBrowserApi) => {
			expect(() => {
				apiBrowserApi.loadDetails();
			}).not.toThrow();
		}));

		it('searches for phrase', waitForAsync(inject([ApiBrowserApi], (apiBrowserApi: ApiBrowserApi) => {
			apiBrowserApi.loadDetails();

			setTimeout(() => {
				apiBrowserApi.search('PE', 'Patrick').then((response: any) => {
					expect(response.page).toBe(performerPage);
					expect(response.content).toBe(performerContent);
				});

				expect(restClientMock.performer.search.post).toHaveBeenCalled();
				expect(restClientMock.performer.search.get).not.toHaveBeenCalled();
			});
		})));

		it('searches for phrase (V2)', waitForAsync(inject([ApiBrowserApi], (apiBrowserApi: ApiBrowserApi) => {
			apiBrowserApi.loadDetails();

			setTimeout(() => {
				apiBrowserApi.search('BO', 'Star Trek Encyclopedia').then((response: any) => {
					expect(response.page).toBe(bookPage);
					expect(response.content).toBe(bookContent);
				});

				expect(restClientV2Mock.book.search.post).toHaveBeenCalled();
				expect(restClientV2Mock.book.search.get).not.toHaveBeenCalled();
			});
		})));

		it('gets all entities', waitForAsync(inject([ApiBrowserApi], (apiBrowserApi: ApiBrowserApi) => {
			apiBrowserApi.loadDetails();

			setTimeout(() => {
				apiBrowserApi.search('PE', '').then((response: any) => {
					expect(response.page).toBe(performerPage);
					expect(response.content).toBe(performerContent);
				});

				expect(restClientMock.performer.search.get).toHaveBeenCalled();
				expect(restClientMock.performer.search.post).not.toHaveBeenCalled();
			});
		})));

		it('gets all entities (V2)', waitForAsync(inject([ApiBrowserApi], (apiBrowserApi: ApiBrowserApi) => {
			apiBrowserApi.loadDetails();

			setTimeout(() => {
				apiBrowserApi.search('BO', '').then((response: any) => {
					expect(response.page).toBe(bookPage);
					expect(response.content).toBe(bookContent);
				});

				expect(restClientV2Mock.book.search.get).toHaveBeenCalled();
				expect(restClientV2Mock.book.search.post).not.toHaveBeenCalled();
			});
		})));

		it('gets single entity', waitForAsync(inject([ApiBrowserApi], (apiBrowserApi: ApiBrowserApi) => {
			apiBrowserApi.loadDetails();

			setTimeout(() => {
				apiBrowserApi.get('PE', 'PEMA0000004852').then((response: any) => {
					expect(response.content).toBe(performerContent);
				});

				expect(restClientMock.performer.get).toHaveBeenCalled();
			});
		})));

		it('gets single entity (V2)', waitForAsync(inject([ApiBrowserApi], (apiBrowserApi: ApiBrowserApi) => {
			apiBrowserApi.loadDetails();

			setTimeout(() => {
				apiBrowserApi.get('BO', 'PEMA0000004852').then((response: any) => {
					expect(response.content).toBe(bookContent);
				});

				expect(restClientV2Mock.book.get).toHaveBeenCalled();
			});
		})));

		it('gets entity URL by UID', waitForAsync(inject([ApiBrowserApi], (apiBrowserApi: ApiBrowserApi) => {
			apiBrowserApi.loadDetails().then(() => {
				expect(apiBrowserApi.getEntityUrl('PEMA0000004852')).toBe('/api/v3/rest/performer?uid=PEMA0000004852&pretty');
				expect(apiBrowserApi.getEntityUrl('BOMB0000001234')).toBe('/api/v2/rest/book?uid=BOMB0000001234&pretty');
				expect(apiBrowserApi.getEntityUrl('TC000000026928')).toBe('/api/v1/rest/tradingCard?uid=TC000000026928&pretty');
				expect(apiBrowserApi.getEntityUrl('TCS00000016833')).toBe('/api/v1/rest/tradingCardSet?uid=TCS00000016833&pretty');
				expect(apiBrowserApi.getEntityUrl('TCD00001683301')).toBe('/api/v1/rest/tradingCardDeck?uid=TCD00001683301&pretty');
			});
		})));

		it('does not get URL of things that are not entities', waitForAsync(inject([ApiBrowserApi], (apiBrowserApi: ApiBrowserApi) => {
			apiBrowserApi.loadDetails().then(() => {
				expect(apiBrowserApi.getEntityUrl('ASINB000000000')).toBeNull();
				expect(apiBrowserApi.getEntityUrl('CU0000000000US')).toBeNull();
			});
		})));
	});
});
