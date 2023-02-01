var COLLECTION_SCRAP = "scrapbook";
var COLLECTION_PAGE = "scrapbookPage";
var ressourcesIdsByFolder = {}
var count = {
    scrapbookCount: 0,
    scrapbookAlreadyMigrated: 0,
    scrapbookMigrated: 0,
    pages: 0,
};

var startTime, endTime;

function getUUID() {
    return UUID().toString().split('"')[1];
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
    if (scrapbook.pageOrder) {
        count.scrapbookAlreadyMigrated++;
    } else {
        var pages = [];
        if( scrapbook.pages) {
            var scrapbookRef = { "$ref": "scrapbook", "$id": scrapbook._id};
            for(let i=0; i < scrapbook.pages.length; i++) {
                let page = scrapbook.pages[i];
                let pageId = getUUID();
                let insert = {
                    '_id': pageId,
                    'scrapbook': scrapbookRef,
                    'version': 0
                };
                let merge = Object.assign(insert, page);
                pages.push(merge);
            }
            pages.sort((p1, p2) => p1.index -  p2.index);
            if (pages && pages.length > 1 && (!pages[0].layers || pages[0].layers.length == 0)) {
                // Remove cover page
                pages.shift();
            }
            db[COLLECTION_PAGE].insert(pages);
            count.pages += pages.length;
        }
        var update = {
            '$set': {
                'version': 0,
                'pageOrder': pages.map(page => page._id)
            },
            '$unset': {"pages": ""}
        };
        db[COLLECTION_SCRAP].update({ '_id': scrapbook._id }, update)
        count.scrapbookMigrated++;
    }
    count.scrapbookCount++;
})
endMeasure("scrapbooks")

print("report")
print("scrapbook migrated:" + count.scrapbookMigrated)
print("scrapbook ignored:" + count.scrapbookAlreadyMigrated)
print("scrapbook count:" + count.scrapbookCount)
print("scrapbook page count:" + count.pages)