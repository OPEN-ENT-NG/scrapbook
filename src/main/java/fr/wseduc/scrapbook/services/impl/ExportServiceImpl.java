package fr.wseduc.scrapbook.services.impl;

import fr.wseduc.scrapbook.services.ExportResult;
import fr.wseduc.scrapbook.services.ExportService;
import fr.wseduc.webutils.data.FileResolver;
import io.vertx.core.Future;
import io.vertx.core.Promise;
import io.vertx.core.Vertx;
import io.vertx.core.buffer.Buffer;
import io.vertx.core.json.JsonArray;
import io.vertx.core.json.JsonObject;
import io.vertx.core.logging.Logger;
import io.vertx.core.logging.LoggerFactory;
import org.entcore.common.user.UserInfos;
import org.entcore.common.utils.Zip;

import java.io.File;
import java.util.HashMap;
import java.util.Map;
import java.util.zip.Deflater;

public class ExportServiceImpl implements ExportService {
    private final static Logger logger = LoggerFactory.getLogger(ExportServiceImpl.class);
    private Vertx vertx;
    private ScrapbookRepositoryEvents scrapbookRepositoryEvents;

    public ExportServiceImpl(Vertx vertx, ScrapbookRepositoryEvents scrapbookRepositoryEvents) {
        this.vertx = vertx;
        this.scrapbookRepositoryEvents = scrapbookRepositoryEvents;
    }

    @Override
    public Future<ExportResult> exportHtml(String resourceId, String resourceName, String exportPath, UserInfos userInfos, String language, String host) {
        final Promise<ExportResult> promise = Promise.promise();

        // Create export dir
        vertx.fileSystem().mkdirs(exportPath, mkDirEvent -> {
            if (mkDirEvent.succeeded()) {
                // Export resources into exportPath
                this.scrapbookRepositoryEvents.exportResourcesAndReturnPath(
                        new JsonArray().add(resourceId),
                        true,
                        true,
                        null, // exportId seems useless here ^^
                        userInfos.getUserId(),
                        new JsonArray(userInfos.getGroupsIds()),
                        exportPath,
                        language,
                        host,
                        exportResourcesEvent -> {
                            if (exportResourcesEvent.getStatus() != null && exportResourcesEvent.getStatus().equals(true)) {
                                vertx.fileSystem().readDir(exportResourcesEvent.getPath() + File.separator + "Documents", readDocumentsDirEvent -> {
                                    if (readDocumentsDirEvent.failed()) {
                                        logger.info("No Documents folder found for scrapbook: " + resourceId);
                                    }
                                    // Get media filenames from exported Documents folder to replace media path in data.json
                                    final Map<String, String> idFilenameMap = new HashMap<>();
                                    if (readDocumentsDirEvent.succeeded()) {
                                        for (String filepath :
                                                readDocumentsDirEvent.result()) {
                                            String[] filepathSplit = filepath.split(File.separator);
                                            String filename = filepathSplit[filepathSplit.length - 1];
                                            // handle some pictures file format without extension, example: _b9694b54-8c07-4ef4-803b-3a3250450935 or image_499845d9-b551-4866-a6fa-e19b88300928
                                            String id = "";
                                            if (filename.contains("_") && !filename.contains(".")) {
                                                id = filename.substring(filename.lastIndexOf("_") + 1);
                                            } else if (filename.contains("_") && filename.contains(".")) {
                                                // media filenames be like: <name>_<id>.<ext>
                                                id = filename.substring(filename.lastIndexOf("_") + 1, filename.lastIndexOf("."));
                                            } else {
                                                // non blocking error
                                                logger.error("Impossible to get file Id in Documents folder for file: " + filepath);
                                            }
                                            idFilenameMap.put(id, filename);
                                        }
                                    }

                                    // Read data JSON file
                                    final String dataJsonFilePath = exportResourcesEvent.getPath() + File.separator + resourceName;
                                    vertx.fileSystem().readFile(dataJsonFilePath, readFileEvent -> {
                                        if (readFileEvent.succeeded()) {
                                            Buffer dataJsonBuffer = readFileEvent.result().getBuffer(0, readFileEvent.result().length());
                                            String dataJsonUpdatedString = dataJsonBuffer.toString();

                                            if (readDocumentsDirEvent.succeeded()) {
                                                // Replace /workspace/documents/id links by ./Documents/filename path in data JSON file
                                                for (String fileId :
                                                        idFilenameMap.keySet()) {
                                                    dataJsonUpdatedString = dataJsonUpdatedString.replaceAll(
                                                            "\\/workspace\\/document\\/" + fileId,
                                                            "./Documents" + File.separator + idFilenameMap.get(fileId));
                                                }
                                            }

                                            // Replace src path starting with //assets to https://[platform]/assets
                                            dataJsonUpdatedString = dataJsonUpdatedString.replaceAll(
                                                    "/assets/themes/",
                                                    "https://" + host + "/assets/themes/");

                                            // Create "data.js" file from updated resource json file, putting the JsonObjet into a "data" variable
                                            final String dataJsFilePath = exportResourcesEvent.getPath() + File.separator + "data.js";
                                            Buffer jsonDataBuffer = Buffer.buffer("const data = ");
                                            jsonDataBuffer.appendString(dataJsonUpdatedString);

                                            vertx.fileSystem().writeFile(dataJsFilePath, jsonDataBuffer, writeDataJsFile -> {
                                                if (writeDataJsFile.succeeded()) {
                                                    // Delete json file
                                                    vertx.fileSystem().delete(dataJsonFilePath, deleteEvent -> {
                                                        // Copy view/exportHtml/index.html to resource path to get zipped
                                                        vertx.fileSystem().copy(FileResolver.absolutePath("view/exportHtml/index.html"), exportResourcesEvent.getPath() + File.separator + "index.html", indexCopyEvent -> {
                                                            if (indexCopyEvent.succeeded()) {
                                                                // Zip folder containing index.html, data.js and Documents folder
                                                                final String zipPath = exportPath + File.separator + resourceName + ".zip";
                                                                Zip.getInstance().zipFolder(exportResourcesEvent.getPath(), zipPath, true, Deflater.BEST_COMPRESSION, zipEvent -> {
                                                                    if ("ok".equals(zipEvent.body().getString("status"))) {
                                                                        promise.complete(new ExportResult(true, zipPath));
                                                                    } else {
                                                                        promise.fail(zipEvent.body().getString("message"));
                                                                    }
                                                                });
                                                            } else {
                                                                promise.fail("An error occurred while copying exportHtml/index.html file. Error: " + indexCopyEvent.cause());
                                                            }
                                                        });
                                                    });
                                                } else {
                                                    promise.fail("Cannot write file: " + dataJsFilePath + ". Error: " + readFileEvent.cause());
                                                }
                                            });
                                        } else {
                                            promise.fail("Cannot read file: " + dataJsonFilePath + ". Error: " + readFileEvent.cause());
                                        }
                                    });
                                });
                            } else {
                                promise.fail("Resources export failed.");
                            }
                        });
            } else {
                promise.fail("Cannot create folder: " + exportPath + ". Error: " + mkDirEvent.cause());
            }
        });

        return promise.future();
    }
}
