var COLLECTION_SCRAP = "scrapbook";
var ressourcesIdsByFolder = {}
var count = 0;
var countScrapbooks = 0;
var countReadAdded = 0;
var countWriteAdded = 0;

var startTime, endTime;

var additionnalReadResources = ["fr-wseduc-scrapbook-controllers-ScrapbookController|viewPage",
                                "fr-wseduc-scrapbook-controllers-ScrapbookController|searchPages"];
var additionnalWriteResources = ["fr-wseduc-scrapbook-controllers-ScrapbookController|updatePage",
                                 "fr-wseduc-scrapbook-controllers-ScrapbookController|savePageOrder",
                                 "fr-wseduc-scrapbook-controllers-ScrapbookController|endModification",
                                 "fr-wseduc-scrapbook-controllers-ScrapbookController|createPage",
                                 "fr-wseduc-scrapbook-controllers-ScrapbookController|deletePage",
                                 "fr-wseduc-scrapbook-controllers-ScrapbookController|keepAlive",
                                 "fr-wseduc-scrapbook-controllers-ScrapbookController|startPageModification",
                                 "fr-wseduc-scrapbook-controllers-ScrapbookController|releaseLocks"];

function addRights(shares, addRights) {
    var modified = false;
    if(shares) {
        for(let i = 0; i < addRights.length ; i++) {
            let share = addRights[i];
            if(!shares[share]) {
                shares[share] = true;
                modified = true;
            }
        }
    }
    return modified;
}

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
startMeasure("scrapbooks");
db[COLLECTION_SCRAP].find({}).forEach(function (scrapbook) {
    var shared = scrapbook.shared;
    if (shared) {
        var modified = false;
        for(let i = 0; i < shared.length; i++) {
            var shares = shared[i];
            if (shares["fr-wseduc-scrapbook-controllers-ScrapbookController|getScrapbook"]) {
                modified = addRights(shares, additionnalReadResources) || modified;
                countReadAdded ++;
            }
            if (shares["fr-wseduc-scrapbook-controllers-ScrapbookController|updateScrapbook"]) {
                modified = addRights(shares, additionnalWriteResources) || modified;
                countWriteAdded ++;
            }
        }
        if (modified) {
            var update = {
                '$set': {
                    'shared': shared
                }
            };
            db[COLLECTION_SCRAP].update({ '_id': scrapbook._id }, update)
            count ++;
        }
    }
    countScrapbooks++;
})
endMeasure("scrapbooks")

print("report")
print("scrapbook total:" + countScrapbooks)
print("scrapbook migrated:" + count)
print("read rights added :" + countReadAdded)
print("write rights added :" + countWriteAdded)