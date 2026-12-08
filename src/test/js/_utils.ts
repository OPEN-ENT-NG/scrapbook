import http, { RefinedResponse, ResponseType } from 'k6/http';

import {
    getHeaders,
    EXPLORER_WAIT_DELAY_AFTER_RESOURCE_CREATION 
} from "./node_modules/edifice-k6-commons/dist/index.js";
import { fail, sleep } from 'k6';
import crypto from 'k6/crypto';
  
const rootUrl = __ENV.ROOT_URL;

export function createScrapbook(title: string, subTitle: string, icon: string): RefinedResponse<ResponseType | undefined> {
    const headers = getHeaders('application/json');
    const payload = JSON.stringify({
        title,
        subTitle,
        icon: `/workspace/document/${icon}`
    });
    return http.post(`${rootUrl}/scrapbook`, payload, {headers});
}

export function createScrapbookOrFail(title: string, subTitle: string, icon: string): ScrapbookCreateionResponseDTO {
    const res = createScrapbook(title, subTitle, icon);
    if (res.status !== 200) {
        fail(`Failed to create scrapbook: ${title}`);
    }
    sleep(EXPLORER_WAIT_DELAY_AFTER_RESOURCE_CREATION); // Wait for explorer to be able to find the new resource
    return JSON.parse(res.body as string) as ScrapbookCreateionResponseDTO;
}

export function getScrapbook(scrapbookId: string): RefinedResponse<ResponseType | undefined> {
    const headers = getHeaders();
    return http.get(`${rootUrl}/scrapbook/get/${scrapbookId}`, {headers});
}

export function getScrapbookOrFail(scrapbookId: string): ScrapbookDTO {
    const res = getScrapbook(scrapbookId);
    if (res.status !== 200) {
        fail(`Failed to get scrapbook with id: ${scrapbookId}`);
    }
    return JSON.parse(res.body as string) as ScrapbookDTO;
}

/**
 * Downloads a document (e.g. the thumbnail /workspace/document/<id> of a resource) and returns the md5 of its content,
 * or null when it cannot be downloaded.
 */
export function getDocumentMd5(documentPath: string): string | null {
    const res = http.get(`${rootUrl}${documentPath}`, {headers: getHeaders(), responseType: 'binary'});
    if (res.status !== 200 || !res.body) {
        console.error(`Failed to download ${documentPath}: status ${res.status}`);
        return null;
    }
    // with responseType 'binary', k6 returns the body as an ArrayBuffer (typed as bytes by @types/k6)
    return crypto.md5(res.body as unknown as ArrayBuffer, 'hex');
}

export type ScrapbookDTO = {
    title: string;
    subTitle: string;
    icon: string;
    _id: string;
    trashed: boolean;
    name: string;
    owner: {
        userId: string;
        displayName: string;
        login: string;
    };
    created: {'$date': string};
    version: number;
}

export type ScrapbookCreateionResponseDTO = {
    title: string;
    subTitle: string;
    icon: string;
    _id: string;
    trashed: boolean;
    name: string;
}