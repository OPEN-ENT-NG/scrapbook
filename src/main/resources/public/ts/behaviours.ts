import { Behaviours, model, http } from "entcore";
import { _ } from "entcore";

var scrapbookResources = {
	read: {
		right: "fr-wseduc-scrapbook-controllers-ScrapbookController|getScrapbook"
	},
	contrib: {
		right: "fr-wseduc-scrapbook-controllers-ScrapbookController|updateScrapbook"
	},
	manager: {
		right: "fr-wseduc-scrapbook-controllers-ScrapbookController|addRights"
	}
};

Behaviours.register('scrapbook', {
	rights: {
		workflow: {
			view: 'fr.wseduc.scrapbook.controllers.ScrapbookController|view',
			create: 'fr.wseduc.scrapbook.controllers.ScrapbookController|createScrapbook',
			print: 'fr.wseduc.scrapbook.controllers.ScrapbookController|print',
			publish: 'fr.wseduc.scrapbook.controllers.ScrapbookController|publishToLibrary',
			createFolder: "fr.wseduc.scrapbook.controllers.FolderController|add"
		},
		resource: {
			read: {
				right: "fr-wseduc-scrapbook-controllers-ScrapbookController|getScrapbook"
			},
			contrib: {
				right: "fr-wseduc-scrapbook-controllers-ScrapbookController|updateScrapbook"
			},
			manager: {
				right: "fr-wseduc-scrapbook-controllers-ScrapbookController|addRights"
			}
		}
	},
	dependencies: {},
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
	},
	loadResources: function(callback){
		http().get('/scrapbook/list/listOwner').done(function(scrapbooks){
			this.resources = _.map(scrapbooks, function(scrapbook){
				scrapbook.icon = scrapbook.icon || '/img/illustrations/scrapbook.png';
				return {
					title: scrapbook.name,
					owner: scrapbook.owner,
					icon: scrapbook.icon,
					path: '/scrapbook#/view-scrapbook/' + scrapbook._id,
					_id: scrapbook._id
				};
			});
			callback(this.resources);
		}.bind(this));
	}
});
