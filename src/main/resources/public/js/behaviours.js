var scrapbookBehaviours = {
	workflow: {
		view: 'fr.wseduc.scrapbook.controllers.ScrapBookController|view',
		print: 'fr.wseduc.scrapbook.controllers.ScrapBookController|print',
		create: 'fr.wseduc.scrapbook.controllers.ScrapBookController|create'
	}
};

Behaviours.register('scrapbook', {
	workflow: function(){
		var workflow = { };
		var documentsWorkflow = scrapbookBehaviours.workflow;
		for(var prop in documentsWorkflow){
			if(model.me.hasWorkflow(documentsWorkflow[prop])){
				workflow[prop] = true;
				if(prop === 'create'){
					workflow[prop] = workflow[prop] && model.me.hasWorkflow('org.entcore.workspace.service.WorkspaceService|addDocument');
				}
			}
		}

		return workflow;
	},
	loadResources: function(callback){
		http().get('/workspace/documents/scrapbooks').done(function(scrapbooks){
			this.resources = _.map(scrapbooks, function(scrapbook){
				scrapbook.thumbnail = '/img/illustrations/scrapbook-default.png';
				return {
					title: scrapbook.name.split('.json')[0],
					owner: {
						name: scrapbook.ownerName,
						userId: scrapbook.owner
					},
					icon: scrapbook.thumbnail,
					path: '/scrapbook#/view-scrapbook/' + scrapbook._id,
					_id: scrapbook._id
				};
			});
			var n = this.resources.length;
			this.resources.forEach(function(scrapbook){
				http().get('/workspace/document/' + scrapbook._id).done(function(data){
					n --;
					var d = JSON.parse(data);
					if(d.icon){
						scrapbook.thumbnail = d.icon;
					}
					if(n === 0){
						callback(this.resources);
					}
				});
			});
		}.bind(this));
	}
});