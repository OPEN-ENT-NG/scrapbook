
var existingRight = "fr-wseduc-scrapbook-controllers-ScrapbookController|getScrapbook"
var newRight = "fr-wseduc-scrapbook-controllers-ScrapbookController|searchPages"
db.scrapbook.find({}).forEach(function (doc) {
    if(addRight(doc)){
        var update = { '$set': {} }
        update["$set"]["shared"] = doc.shared;
        db.scrapbook.update({ _id: doc._id }, update)
        print("UPDATE SCRAPBOOK: "+ doc._id)
    }
})
function addRight(doc) {
    let changed = false;
    if (!doc.shared) {
        return changed;
    }
    for (var i = 0; i < doc.shared.length; i++) {
        var item = doc.shared[i];
        if(item[existingRight]){
            item[newRight] = true;
            changed = true;
        }
    }
    return changed;
}