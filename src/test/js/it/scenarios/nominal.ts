import { describe } from "https://jslib.k6.io/k6chaijs/4.3.4.0/index.js";

import {
  authenticateWeb,
  getUsersOfSchool,
  getRandomUserWithProfile,
  Session,
  Structure,
  createAndSetRole,
  linkRoleToUsers,
  uploadFile,
  getExplorerResourcesOrFail,
  createUserAndGetData,
  createEmptyStructure,
  activateUsers,
  ExplorerResourceDTO
} from '../../node_modules/edifice-k6-commons/dist/index.js';

import { createScrapbookOrFail, getScrapbookOrFail } from "../../_utils.ts";  
import { check, sleep } from "k6";

const maxDuration = __ENV.MAX_DURATION || "5m";
const schoolName = __ENV.DATA_SCHOOL_NAME || "General - One user";
const gracefulStop = parseInt(__ENV.GRACEFUL_STOP || "2s");

export const options = {
  setupTimeout: "1h",
  thresholds: {
    checks: ["rate == 1.00"],
  },
  scenarios: {
    testNominal: {
      executor: "per-vu-iterations",
      exec: "testNominal",
      vus: 1,
      maxDuration: maxDuration,
      gracefulStop,
    },
  }
};

type InitData = {
  head: Structure;
}

const dataRootPath = __ENV.DATA_ROOT_PATH;

let fileToUpload: ArrayBuffer;
try {
  fileToUpload = open(`${dataRootPath}/small.png`, "b");
} catch(e) {
  fileToUpload = open(`${dataRootPath}/data/small.png`, "b");
}

export function setup() {
  let structure: Structure | null = null;
  describe("[Scrapbook-Init] Initialize data", () => {
    <Session>authenticateWeb(__ENV.ADMC_LOGIN, __ENV.ADMC_PASSWORD);
    structure = createEmptyStructure(`${schoolName}`, true)
    createUserAndGetData({
      firstName: "Uploader",
      lastName: "User",
      "type": "Teacher",
      structureId: structure.id,
      birthDate: "2020-01-01",
      positionIds: []
    })
    activateUsers(structure);
    const roles = [
      createAndSetRole('Espace documentaire'),
      createAndSetRole('Archive'),
      createAndSetRole('Cahier Multimédia'),
    ];
    const groups = [
        `Teachers from group ${structure.name}.`,
        `Enseignants du groupe ${structure.name}.`,
        `Students from group ${structure.name}.`,
        `Élèves du groupe ${structure.name}.`,
        `Relatives from group ${structure.name}.`,
        `Parents du groupe ${structure.name}.`
    ]
    for (const role of roles) {
      linkRoleToUsers(structure, role, groups);
    }
  });
  return { head: structure };
}

export function testNominal(data: InitData) {
  describe('[Scrapbook] Nominal test', () => {
    <Session>authenticateWeb(__ENV.ADMC_LOGIN, __ENV.ADMC_PASSWORD);
    const headUsers = getUsersOfSchool(data.head);
    const teacher1 = getRandomUserWithProfile(headUsers, 'Teacher');

    console.log("Authenticate teacher1 " + teacher1.login);
    authenticateWeb(teacher1.login);

    console.log("Upload file as cover...");
    const uploadedFile = uploadFile(fileToUpload, "small.png");
    const fileId = uploadedFile._id;

    let scrapbook = createScrapbookOrFail("My Scrapbook", "A wonderful scrapbook", fileId);
    sleep(3); // Let explorer index the new scrapbook
    const explorerResources = getExplorerResourcesOrFail({
      application: "scrapbook",
      resourceType: "scrapbook",
      trashed: false
    });
    console.log(`Response from scrapbook : ${JSON.stringify(scrapbook)}`);
    console.log(`Response from explorer : ${JSON.stringify(explorerResources)}`);
    const explorerScrapbook = explorerResources.resources.filter((r: ExplorerResourceDTO) => r.assetId === scrapbook._id)[0];
    console.log(`Scrapbook from explorer : ${JSON.stringify(explorerScrapbook)}`);
    check(explorerScrapbook, {
      "Explorer should return the new scrapbook": (res) => res !== undefined,
      "Thumbnail should be the uploaded file": (res) => {
        return res?.thumbnail.endsWith(fileId)
      },
      "Title and subtitle should be correct": (res) => {
        return res?.name === "My Scrapbook" && res?.description === "A wonderful scrapbook";
      }
    });
    scrapbook = getScrapbookOrFail(scrapbook._id);
    check(scrapbook, {
      "Scrapbook retrieved from scrapbook app should have the correct cover": (s) => s.icon.endsWith(fileId),
      "Title and subtitle retrieved from scrapbook app should be correct": (s) => {
        return s.title === "My Scrapbook" && s.subTitle === "A wonderful scrapbook";
      }
    });

  });
}
