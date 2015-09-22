function Layer(type){
	if(typeof type === 'string'){
		this.media = {
			type: type
		};
		if(type === 'text'){
			this.h = 200;
			this.w = 330;
		}
	}
	else if(typeof type === 'object'){
		if(!type.z){
			type.z = 0;
		}
		this.updateData(type);
	}
}

function Page(data){
	this.collection(Layer, {
		moveToTop: function(layer){
			layer.z = this.nextLayerIndex();
		},
		nextLayerIndex: function(){
			var layerIndex = 0;
			this.all.forEach(function(item){
				if(item.z > layerIndex){
					layerIndex = item.z + 1;
				}
			});
			return layerIndex;
		},
		addLayer: function(layer){
			layer.id = this.length();
			this.push(layer);
			this.moveToTop(layer);
		}
	});

	if(data && data.layers){
		this.layers.load(data.layers);
	}
}

Page.prototype.toJSON = function(){
	return {
		background: this.background,
		backgroundColor: this.backgroundColor,
		index: this.index,
		layers: _.map(this.layers.all, function(layer){
			return {
				x: layer.x,
				y: layer.y,
				w: layer.w,
				h: layer.h,
				z: layer.z,
				media:{
					type: layer.media.type,
					src: layer.media.src
				}
			}
		})
	}
};

function Scrapbook(data){
	this.collection(Page, {});

	if(data){
		if(!this.pageIndex){
			this.pageIndex = 0;
		}

		http().get('/scrapbook/get/' + data._id).done(function(content){
			this.updateData({
				icon: content.icon,
				subTitle: content.subTitle,
				title: content.title,
				loaded: true,
				modified: content.modified || this.modified,
				owner: content.owner || this.owner,
				_id: content._id || this._id
			});

			if(content.pages){
				this.pages.load(content.pages);
			}
		}.bind(this))
	}
}

Scrapbook.prototype.getPage = function(pageIndex){
	return this.pages.findWhere({ index: pageIndex - 1 }) || this.pages.all[pageIndex];
};

Scrapbook.prototype.newPage = function(){
	var newPage = new Page();
	this.pages.splice(this.pageIndex + 1, 0, newPage);
	return newPage;
};

Scrapbook.prototype.duplicatePage = function(index){
	var newPage = new Page();
	this.pages.all[index].layers.forEach(function(layer){
		newPage.layers.push(new Layer({
			x: layer.x,
			y: layer.y,
			w: layer.w,
			h: layer.h,
			media:{
				type: layer.media.type,
				src: layer.media.src
			}
		}))
	});
	newPage.background = this.pages.all[index].background ? this.pages.all[index].background : undefined
	newPage.backgroundColor = this.pages.all[index].backgroundColor ? this.pages.all[index].backgroundColor : undefined
	this.pages.push(newPage);
	return newPage;
}

Scrapbook.prototype.removePage = function(pageIndex){
	this.pages.removeAt(pageIndex);
};

Scrapbook.prototype.save = function(){
	var content = {
		title: this.title,
		subTitle: this.subTitle,
		icon: this.icon,
		pages: this.pages.all
	};
	http().putJson('/scrapbook/' + this._id, content);
	notify.info('scrapbook.saved');
};

Scrapbook.prototype.create = function(){
	var content = {
		title: this.title,
		subTitle: this.subTitle,
		icon: this.icon
	};

	http().postJson('/scrapbook', content).done(function(){
		model.myScrapbooks.sync();
	}.bind(this));
};

Scrapbook.prototype.removeIcon = function(){
	this.icon = undefined;
	this.trigger('change');
};

function Folder(api){
	this.updateData(api);
	var folder = this;

	this.collection(Scrapbook, {
		behaviours: 'scrapbook',
		sync: function(){
			http().get(api.get).done(function(data){
				this.load(data);
				folder.trigger('change');
			}.bind(this))
		},
		remove: function(){
			this.selection().forEach(function(scrapbook){
				if(api.name === 'trash'){
					http().delete('/scrapbook/' + scrapbook._id);
				}
				else{
					http().put('/scrapbook/' + scrapbook._id + '/trash');
				}
			});
			this.removeSelection();
		}
	});
}


model.build = function(){
	this.makeModels([Folder, Page, Scrapbook, Layer]);
	model.me.workflow.load(['scrapbook']);

	this.myScrapbooks = new Folder({
		name: 'myScrapbooks',
		get: '/scrapbook/list/listOwner'
	});
	this.sharedScrapbooks = new Folder({
		name: 'sharedScrapbooks',
		get: '/scrapbook/list/listShared'
	});
	this.trash = new Folder({
		name: 'trash',
		get: '/scrapbook/list/listTrashed'
	});

	this.trash.restore = function(){
		this.scrapbooks.selection().forEach(function(scrapbook){
			http().put('/scrapbook/' + scrapbook._id + '/recover');
		});
		this.scrapbooks.removeSelection();
		model.myScrapbooks.sync();
		model.sharedScrapbooks.sync();
	};

	this.sharedScrapbooks.copyInMyScrapbooks = function(){
		notify.info('')
        this.scrapbooks._selection.forEach(function(item){
            http().get('/scrapbook/get/' + item._id).done(function(content){
                var postObj = {
                    title: content.title,
                    subTitle: content.subTitle,
                    icon: content.icon
                }

                http().postJson('/scrapbook', postObj).done(function(reply){
                    var scrapbookCopy = new Scrapbook();
                    scrapbookCopy.title = content.title;
                    scrapbookCopy.subTitle = content.subTitle;
                    scrapbookCopy.icon = content.icon;
                    scrapbookCopy.pages.load(content.pages);
                    scrapbookCopy._id = reply._id;

                    scrapbookCopy.save();
                    model.myScrapbooks.sync();
                }.bind(this));


            });
        });
	};
};
