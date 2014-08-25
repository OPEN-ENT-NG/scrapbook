var scrapbookResources = {
	read: {
		right: "fr-wseduc-scrapbook-controllers-ScrapbookController|getScrapbook"
	},
	contrib: {
		right: "fr-wseduc-scrapbook-controllers-ScrapbookController|updateScrapbook"
	},
	manager: {
		right: "fr-wseduc-scrapbook-controllers-ScrapbookController|addRights",
	}
}

Behaviours.register('scrapbook', {
	rights: {
		workflow: {
			view: 'fr.wseduc.scrapbook.controllers.ScrapbookController|view',
			create: 'fr.wseduc.scrapbook.controllers.ScrapbookController|createScrapbook',
			print: 'fr.wseduc.scrapbook.controllers.ScrapBookController|print',
		}
	},
	dependencies: {
		workflow: {
			create: 'org.entcore.workspace.service.WorkspaceService|addDocument'
		}
	},
	resource: function(resource){
		if(!resource.myRights){
			resource.myRights = {};
		}

		for(var behaviour in scrapbookResources){
			if(model.me.hasRight(resource, scrapbookResources[behaviour]) || model.me.userId === resource.owner.userId){
				if(resource.myRights[behaviour] !== undefined){
					resource.myRights[behaviour] = resource.myRights[behaviour] && scrapbookResources[behaviour];
				}
				else{
					resource.myRights[behaviour] = scrapbookResources[behaviour];
				}
			}
		}

		if(model.me.userId === resource.owner){
			resource.myRights.share = scrapbookResources[behaviour];
		}

		return resource;
	},
	resourceRights: function(){
		return ['read', 'contrib', 'manager']
	}
});
