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

		if(data._id){

		}
		if(data.pages){
			this.pages.load(data.pages);
		}
	}
}

Scrapbook.prototype.get = function(cb){
    http().get('/scrapbook/get/' + this._id).done(function(content){
        if(!this.pageIndex){
			this.pageIndex = 0;
		}

        this.updateData({
            icon: content.icon,
            subTitle: content.subTitle,
            title: content.title,
            modified: content.modified || this.modified,
            owner: content.owner || this.owner,
            _id: content._id || this._id
        });

        content.pages = _.map(content.pages, function(page, index){
            if(!page.index){
                page.index = index;
            }
            return page;
        });

        if(content.pages){
            this.pages.load(content.pages);
        }

        if(typeof cb === 'function'){
            cb()
        }
    }.bind(this))
}

Scrapbook.prototype.getPage = function(pageIndex){
	return this.pages.findWhere({ index: pageIndex }) || this.pages.all[pageIndex];
};

Scrapbook.prototype.newPage = function(newPage){
	if(!newPage){
		newPage = new Page();
	}

	newPage.index = this.pageIndex;
	this.pages.forEach(function(page){
		if(page.index >= newPage.index){
			page.index ++;
		}
	});

	this.pages.splice(this.pageIndex, 0, newPage);
	return newPage;
};

Scrapbook.prototype.duplicatePage = function(index){
	var newPage = new Page();
	this.getPage(index).layers.forEach(function(layer){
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
	newPage.background = this.getPage(index).background ? this.getPage(index).background : undefined;
	newPage.backgroundColor = this.getPage(index).backgroundColor ? this.getPage(index).backgroundColor : undefined;
	this.newPage(newPage);
	return newPage;
};

Scrapbook.prototype.removePage = function(pageIndex){
	this.pages.all = this.pages.reject(function(page){
		return page.index === pageIndex;
	});
	this.pages.forEach(function(page){
		if(page.index > pageIndex){
			page.index --;
		}
	})
};

Scrapbook.prototype.save = function(cb, sendNotification){
	var content = {
		title: this.title,
		subTitle: this.subTitle,
		coverColor: this.coverColor,
		icon: this.icon,
		pages: this.pages.all,
		userFolderId: this.userFolderId
	};
	http().putJson('/scrapbook/' + this._id, content).done(function(){
		if(typeof cb === 'function'){
			cb();
		}
	});
	if(sendNotification){
		notify.info('scrapbook.saved');
	}

};

Scrapbook.prototype.trash = function(){
	http().put('/scrapbook/' + this._id + '/trash').done(function(){
		model.myScrapbooks.scrapbooks.sync();
		model.trash.scrapbooks.sync();
	});
};

Scrapbook.prototype.create = function(cb){
	var content = {
		title: this.title,
		subTitle: this.subTitle,
		icon: this.icon,
		userFolderId: this.userFolderId,
		coverColor: this.coverColor
	};

	http().postJson('/scrapbook', content).done(function(){
		model.myScrapbooks.sync();
		model.myScrapbooks.one('scrapbooks.sync', function(){
			if(typeof cb === 'function'){
				cb();
			}
		});
	}.bind(this));
};

Scrapbook.prototype.removeIcon = function(){
	this.icon = undefined;
	this.trigger('change');
};

function Folder(api){
	this.updateData(api);

	this.collection(Scrapbook, {
		behaviours: 'scrapbook',
		sync: api.get,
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

function UserFolder(){}

UserFolder.prototype.api = {
	post: '/scrapbook/folder',
	put: '/scrapbook/folder/:_id',
	delete: '/scrapbook/folder/:_id'
};

UserFolder.prototype.toJSON = function(){
	return {
		title: this.title
	}
};

UserFolder.prototype.empty = function(){
	model.myScrapbooks.scrapbooks.inUserFolder(this).forEach(function(scrapbook){
		scrapbook.userFolderId = undefined;
		scrapbook.save();
		scrapbook.trash();
	});
};

model.build = function(){
	this.makeModels([Folder, Page, Scrapbook, Layer, UserFolder]);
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
			http().put('/scrapbook/' + scrapbook._id + '/recover').done(function(){
				model.myScrapbooks.scrapbooks.sync();
				model.sharedScrapbooks.scrapbooks.sync();
			});
		});
		this.scrapbooks.removeSelection();
	};

	var copyScrapbooks = function(copyInRoot){
	    return function (callback){
	        this.scrapbooks.selection().forEach(function(item){
	            http().get('/scrapbook/get/' + item._id).done(function(content){
	                content._id = undefined;
	                content.title = content.title + lang.translate('copy.title');
	                var postObj = {
	                    title: content.title,
	                    subTitle: content.subTitle,
	                    icon: content.icon,
	                    userFolderId: content.userFolderId
	                };

	                if (copyInRoot) {
	                    postObj.userFolderId = undefined;
	                }

	                http().postJson('/scrapbook', postObj).done(function(reply){
	                    var scrapbookCopy = new Scrapbook(content);
	                    if (copyInRoot) {
	                        scrapbookCopy.userFolderId = undefined;
	                    }
	                    scrapbookCopy._id = reply._id;
	                    scrapbookCopy.save();
	                    model.myScrapbooks.sync();
	                    model.myScrapbooks.scrapbooks.one('change', function(){
	                        if(typeof callback === 'function'){
	                            callback();
	                        }
	                    });
	                }.bind(this));
	            });
	        });
	    };
	};

	this.sharedScrapbooks.copyInMyScrapbooks = copyScrapbooks(true);
	this.myScrapbooks.copyInMyScrapbooks = copyScrapbooks(false);
	this.myScrapbooks.collection(UserFolder, {
		sync: '/scrapbook/folder/list/all',
		removeSelection: function(){
			this.selection().forEach(function(folder){
				folder.empty();
			});
			Collection.prototype.removeSelection.call(this);
		}
	});
	this.myScrapbooks.scrapbooks.inUserFolder = function(userFolder){
		return this.filter(function(scrapbook){
			return (!userFolder && !scrapbook.userFolderId) || (userFolder && userFolder._id === scrapbook.userFolderId);
		});
	};
};
