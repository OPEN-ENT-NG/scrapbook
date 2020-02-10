var count = 0, countFix = 0, countDuplicate = 0, countUpdate = 0;
db.scrapbook.find({}).forEach(function (scrapbook) {
    var indexes = {}
    var incIndex = false;
    var makeUnique = false
    scrapbook.pages.forEach((p, i) => {
        if (indexes[p.index]) {
            makeUnique = true;
        }
        indexes[p.index] = true;
        if (i !== 0 && p.index === 0) {
            incIndex = true;
        }
    });
    if (incIndex) {
        scrapbook.fixIndex = true;
        scrapbook.pages.forEach((p, i) => {
            if (i !== 0) {
                p.index++;
            }
        });
        countFix++;
    }
    if (makeUnique) {
        scrapbook.fixUnicity = true;
        scrapbook.pages.sort((a,b) => (a.index > b.index) ? 1 : ((b.index > a.index) ? -1 : 0)); 
        scrapbook.pages.forEach((p, i) => {
            p.index = i;
        });
        countDuplicate++;
    }
    count++;
    if (incIndex || makeUnique) {
        db.scrapbook.update({ _id: scrapbook._id }, {'$set':{'pages':scrapbook.pages}})
        countUpdate++;
    }
});
print("Nb scrapbook total:" + count);
print("Nb scrapbook to fix:" + countFix);
print("Nb scrapbook with duplicate:" + countDuplicate)
print("Nb scrapbook updated:" + countUpdate)
