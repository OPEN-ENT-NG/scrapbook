db.scrapbook.find({"shared.0" : { "$exists" : true }}, {"_id":1, "shared":1}).forEach(function(doc) {
    doc.shared.forEach(function(share){
        if (share.hasOwnProperty("fr-wseduc-scrapbook-controllers-ScrapbookController|getScrapbook"))
            share["fr-wseduc-scrapbook-controllers-ScrapbookController|copyScrapbook"] = true;
    });
    db.scrapbook.update({"_id" : doc._id}, { $set : { "shared" : doc.shared}});
  });
  