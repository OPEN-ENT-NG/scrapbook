import { describe } from "https://jslib.k6.io/k6chaijs/4.3.4.0/index.js";

import {
  authenticateWeb,
  Session,
  Structure,
  createAndSetRole,
  linkRoleToUsers,
  launchExportOrFail,
  verifyExportFiles,
  downloadExportFile,
  uploadFile,
  createUserAndGetData,
  createEmptyStructure,
  activateUsers,
  parseZip,
  getZipTree,
  EXPORT_TIMEOUT,
  UserInfo,
  UserInfo
} from '../../node_modules/edifice-k6-commons/dist/index.js';

import { createScrapbookOrFail } from "../../_utils.ts";  
import { check, fail, sleep } from "k6";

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
  head: Structure
  user: UserInfo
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
  let user = null;
  describe("[Scrapbook-Init] Initialize data", () => {
    <Session>authenticateWeb(__ENV.ADMC_LOGIN, __ENV.ADMC_PASSWORD);
    structure = createEmptyStructure(`${schoolName}`, true)
    user = createUserAndGetData({
      firstName: "Uploader" + Date.now(),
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
  return { head: structure, user };
}

export function testDuplication(data: InitData) {
  describe('[Scrapbook] Duplication', () => {
    <Session>authenticateWeb(__ENV.ADMC_LOGIN, __ENV.ADMC_PASSWORD);
    const teacher1 = data.user;
    console.log("Authenticate teacher1 " + teacher1.login);
    authenticateWeb(teacher1.login);

    console.log("Upload file as cover...");
    const uploadedFile = uploadFile(fileToUpload, "small.png");
    const fileId = uploadedFile._id;
    const name = "My Scrapbook " + Date.now();
    createScrapbookOrFail(name, "A wonderful scrapbook", fileId);


    let exportId = launchExportOrFail(["scrapbook"]);
    console.log(`Export launched with id ${exportId}, waiting for it to be ready...`);
    // Call verifyExportFiles in a loop until the export is ready (i.e. status 200) or until a timeout is reached
    const startTime = Date.now();
    let exportReady = false;
    while (!exportReady && (Date.now() - startTime) < EXPORT_TIMEOUT) { // 30 minutes timeout
      const verifyRes = verifyExportFiles(exportId);
      if (verifyRes.status === 200) {
        exportReady = true;
      } else if(verifyRes.status === 500) {
        fail(`Export failed with status 500. Response: ${verifyRes.body}`);
      } else if(verifyRes.status === 404) {
        fail(`Export not found with status 404. Response: ${verifyRes.body}`);
      } else {
        console.log(`Export not ready yet (status: ${verifyRes.status}; body: ${verifyRes.body}). Retrying ...`);
        sleep(1);
      }
    }
    check(exportReady, {
      "export should be ready within timeout": (ready) => ready,
    });
    if (!exportReady) {
      return;
    }
    console.log("Export is ready, downloading file...");
    const downloadRes = downloadExportFile(exportId);
    check(downloadRes, {
      "should download export file successfully": (r) => r.status === 200,
    });
    
    // Parse the ZIP archive
    console.log("Parsing ZIP archive...");
    const zipArchive = parseZip(downloadRes.body);
    console.log(`ZIP contains ${zipArchive.fileCount} files and ${zipArchive.directoryCount} directories`);
    
    // Display the ZIP tree structure
    const tree = getZipTree(zipArchive);
    console.log("ZIP archive structure:");
    tree.forEach((path: string) => console.log(`  ${path}`));
    
    // Check basic structure
    check(zipArchive, {
      "archive should contain files": (archive) => archive.fileCount > 0,
      "archive should have entries": (archive) => archive.entries.size > 0,
    });
    
    // Check for specific uploaded files
    check(tree, {
      "archive should contain Scrapbook": (t) => tree.some((path: string) => path.endsWith(name)),
      "archive should contain small.png": (t) => tree.some((path: string) => path.match("small_.*\\.png")),
    });

  });
}
