import http from 'k6/http';
import exec from 'k6/execution';
import { check, sleep } from 'k6';
import chai, { describe, expect } from 'https://jslib.k6.io/k6chaijs/4.3.4.2/index.js';
import {authenticateOAuth2, authenticateWeb, getConnectedUserId, getHeaders, searchUser} from '../../utils/user.utils.js';
import {getMetricValue} from '../../utils/metrics.utils.js';
import {BASE_URL} from '../../utils/env.utils.js';
import { Session } from '../../utils/authentication.utils.js';
import { FormData } from 'https://jslib.k6.io/formdata/0.0.2/index.js';

const USER_WEB_LOGIN = __ENV.USER_WEB_LOGIN;
const USER_WEB_PWD = __ENV.USER_WEB_PWD;
const scrapbookId = __ENV.SCRAPBOOK_ID;
const pageId = __ENV.SCRAPBOOK_PAGE_ID;
const now = Date.now();

chai.config.logFailures = true;

export const options = {
  thresholds: {
    checks: ['rate == 1.00'],
  },
  scenarios: {
    start_lot_of_modifications: {
     exec: 'loadALot',
     executor: "constant-vus",
     vus: 1,
     duration: '60s'
    }
  }
};

let webSession = new Session(null, null, -1);
let webUserId;
let version = -1;


export function loadALot (){
    describe("[CMA] authentication", () => {
      if (webSession.isExpired()) {
        console.log("CMA - Authentication")
        webSession = authenticateWeb(USER_WEB_LOGIN, USER_WEB_PWD);
      } else {
        const jar = http.cookieJar();
        jar.set(BASE_URL, 'oneSessionId', webSession.token);
        for(const cookie of webSession.cookies) {
          jar.set(BASE_URL, cookie.name, cookie.value);
        }
      }
      const session = webSession;
      if(!webUserId) {
        webUserId = getConnectedUserId(session);
      }
    })
    if(version < 0) {
        describe("[CMA] get page", () => {
            const session = webSession;
            const headers = getHeaders(session);
            const response = http.get(
              `${BASE_URL}/scrapbook/${scrapbookId}/pages/${pageId}`, { redirects: 0, headers });
            check(response, {
              'could get scrapbook page': r => r.status == 200
            });
            if(response.status !== 200) {
                console.error("Cannot get scrapbook page");
                exec.test.abort();
            }
            version = response.json()["version"];
        });
    }
    describe("[CMA] start modification", () => {
        const session = webSession;
        const headers = getHeaders(session);
        const response = http.post(
          `${BASE_URL}/scrapbook/${scrapbookId}/pages/${pageId}/start-modification`,
           `${version}`, { redirects: 0, headers });
        const checksOk = check(response, {
          'modification started': r => r.status == 200,
          'no error was received': r => !r.json()["error"]
        });
        if(checksOk) {
            version = response.json().page.version;
        } else {
            console.error("Could not start modification");
            console.error(response);
            exec.test.abort();
        }
    })
    describe("[CMA] release locks", () => {
        const session = webSession;
        const headers = getHeaders(session);
        const response = http.post(`${BASE_URL}/scrapbook/${scrapbookId}/release-locks`,
           '', { redirects: 0, headers });
        const checkOk = check(response, { 'locked released': r => r.status == 200 });
        if(!checkOk) {
            console.error("Could not release locks");
            console.error(response);
            exec.test.abort();
        }
        version += 1;
    })
    describe("[CMA] keep alive", () => {
        const session = webSession;
        const headers = getHeaders(session);
        http.post(`${BASE_URL}/scrapbook/${scrapbookId}/pages/${pageId}/keep-alive`,
           '', { redirects: 0, headers });
    })
}

