var COLLECTION_SCRAP = "scrapbook";
var COLLECTION_FOLDER = "scrapbookFolder";
var ressourcesIdsByFolder = {}
var count = {
    scrapbookWithFolder: 0,
    scrapbookWithoutFolder: 0,
    scrapbookCount: 0,
    foldersShouldMatch: 0,
    foldersMatch: 0,
    foldersNotMatch: 0,
    foldersCount: 0
};

var startTime, endTime;
function startMeasure(name) {
    print("event;start measuring;" + name);
    startTime = new Date();
}
function endMeasure(name) {
    endTime = new Date();
    var timeDiffMs = endTime - startTime; //in ms
    var timeDiffSeconds = (timeDiffMs / 1000);
    var timeDiffMinutes = timeDiffSeconds / 60;
    var seconds = Math.round(timeDiffSeconds);
    var minutes = Math.round(timeDiffMinutes);
    print("event;end measuring:" + minutes + " minutes (" + seconds + "seconds);" + name);
}
//
startMeasure("scrapbooks")
db[COLLECTION_SCRAP].find({}).forEach(function (scrapbook) {
    if (scrapbook.userFolderId) {
        if (!ressourcesIdsByFolder[scrapbook.userFolderId]) {
            ressourcesIdsByFolder[scrapbook.userFolderId] = [];
            count.foldersShouldMatch++;
        }
        ressourcesIdsByFolder[scrapbook.userFolderId].push(scrapbook._id)
        count.scrapbookWithFolder++;
    }else{
        count.scrapbookWithoutFolder++;
    }
    count.scrapbookCount++;
})
endMeasure("scrapbooks")
//DROP INDEX
startMeasure("folders")
db[COLLECTION_FOLDER].find({}).forEach(function (folder) {
    if (ressourcesIdsByFolder[folder._id]) {
        var update = { '$set': {} }
        update["$set"]["ressourceIds"] = ressourcesIdsByFolder[folder._id];
        db[COLLECTION_FOLDER].update({ _id: folder._id }, update)
        count.foldersMatch++;
    }else{
        count.foldersNotMatch++;
    }
    count.foldersCount++;
})
endMeasure("folders")
//

print("report")
print("folders updated:" + count.foldersMatch)
print("folders not updated:" + count.foldersNotMatch)
print("folders that should be updated:" + count.foldersShouldMatch)
print("folders count:" + count.foldersCount)
print("scrapbook migrated:" + count.scrapbookWithFolder)
print("scrapbook ignored:" + count.scrapbookWithoutFolder)
print("scrapbook count:" + count.scrapbookCount)