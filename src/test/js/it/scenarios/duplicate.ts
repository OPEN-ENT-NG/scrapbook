import { describe } from "https://jslib.k6.io/k6chaijs/4.3.4.0/index.js";

import {
  authenticateWeb,
  getUsersOfSchool,
  getRandomUserWithProfile,
  Session,
  Structure,
  createAndSetRole,
  linkRoleToUsers,
  uploadZip,
  uploadFile,
  downloadFile,
  getExplorerResourcesOrFail,
  createUserAndGetData,
  createEmptyStructure,
  activateUsers,
  ExplorerResourceDTO,
  duplicateResourceOrFail,
  EXPLORER_WAIT_DELAY_AFTER_RESOURCE_CREATION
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
    testDuplication: {
      executor: "per-vu-iterations",
      exec: "testDuplication",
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

export function testDuplication(data: InitData) {
  describe('[Scrapbook] Duplication', () => {
    <Session>authenticateWeb(__ENV.ADMC_LOGIN, __ENV.ADMC_PASSWORD);
    const headUsers = getUsersOfSchool(data.head);
    const teacher1 = getRandomUserWithProfile(headUsers, 'Teacher');

    console.log("Authenticate teacher1 " + teacher1.login);
    authenticateWeb(teacher1.login);

    console.log("Upload file as cover...");
    const uploadedFile = uploadFile(fileToUpload, "small.png");
    const fileId = uploadedFile._id;
    const name = "My Scrapbook " + Date.now();
    let scrapbook = createScrapbookOrFail(name, "A wonderful scrapbook", fileId);
    const duplicationId = duplicateResourceOrFail("scrapbook", scrapbook._id);
    sleep(EXPLORER_WAIT_DELAY_AFTER_RESOURCE_CREATION);
    const explorerResources = getExplorerResourcesOrFail({
      application: "scrapbook",
      resourceType: "scrapbook",
    });
    const explorerResourcesWithName = explorerResources.resources.filter((r: ExplorerResourceDTO) => r.name.startsWith(name));
    console.log(`Response from explorer : ${JSON.stringify(explorerResourcesWithName)}`);
    check(explorerResourcesWithName, {
      "Explorer should return the 2 scrapbooks": (res) => res.length === 2,
      "Duplicated scrapbook should have the same thumbnail as original": (res) => {
        const original = res.find((r: ExplorerResourceDTO) => r.assetId === scrapbook._id);
        const duplicate = res.find((r: ExplorerResourceDTO) => r.assetId === duplicationId);
        return original?.thumbnail === duplicate?.thumbnail && original?.thumbnail === fileId;
      },
      "Title and subtitle should be correct for duplicated scrapbook": (res) => {
        // const duplicate = res.find((r: ExplorerResourceDTO) => r.name.indexOf(" - ") > 0);
        // the duplicata is the one with the longest name
        const duplicate = res.reduce((prev: ExplorerResourceDTO, current: ExplorerResourceDTO) => {
          return prev.name.length > current.name.length ? prev : current
        });
        return duplicate?.description === "A wonderful scrapbook";
      }
    });

  });
}
