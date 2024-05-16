db.scrapbookFolder.createIndex({created:1},{background: true,name:"idx_created"});
db.scrapbook.createIndex({created:1},{background: true,name:"idx_created"});
db.scrapbookPage.createIndex({createdAt:1},{background: true,name:"idx_createdAt"});
