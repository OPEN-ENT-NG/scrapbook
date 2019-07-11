import { _, Rights } from 'entcore';
import { http, notify, model as baseModel, Collection, idiom, BaseModel } from 'entcore';

interface ScrapbookModel extends BaseModel{
	myScrapbooks: any;
	sharedScrapbooks: any;
	trash: any;
	build: any;
}

const model = baseModel as ScrapbookModel;
const drawzoneW = 790, drawzoneH = 575;

export const scrapbook = {
	Layer: function(type){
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
	},
	Page: function(data?){
		this.collection(scrapbook.Layer, {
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
				this.autoPlaceLayer(layer);
			},
			autoPlaceLayer: function(layer){
				const isThereALayerHere = function(x: number, y: number) {
					const found = this.all.find(el => {
						const threshold = 24;
						return el.x > x - threshold && el.x < x + threshold 
							&& el.y > y - threshold && el.y < y + threshold 
					});
					if (!found || found === layer) return false;
					return true;
				}.bind(this);
				let x = 0, y = 0;
				while (isThereALayerHere(x, y)) {
					x += 24;
					y += 24;
				}
				layer.x = x;
				layer.y = y;
				layer.w = layer.x + layer.w > drawzoneW ? drawzoneW - layer.x : layer.w;
				layer.h = layer.y + layer.h > drawzoneH ? drawzoneH - layer.y : layer.h;
			},
			
		});

		if(data && data.layers){
			this.layers.load(data.layers);
		}
	},
	Scrapbook: function(data?){
		this.rights = new Rights(this)
		Object.defineProperty(this, "myRights",{get : function(){
			return this.rights.myRights;
		},set:function(m){this.rights.myRights = m}})
		this.collection(scrapbook.Page, {});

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

		this.behaviours("scrapbook");
	},
	Folder: function(api){
		this.updateData(api);

		this.collection(scrapbook.Scrapbook, {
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
	},
	UserFolder: function(){}
}

scrapbook.Page.prototype.toJSON = function(){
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

scrapbook.Scrapbook.prototype.get = function(cb){
    http().get('/scrapbook/get/' + this._id).done(function(content){
        if(!this.pageIndex){
			this.pageIndex = 0;
		}

        this.updateData({
			coverColor: content.coverColor,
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

scrapbook.Scrapbook.prototype.getPage = function(pageIndex){
	return this.pages.findWhere({ index: pageIndex }) || this.pages.all[pageIndex];
};

scrapbook.Scrapbook.prototype.newPage = function(newPage){
	if(!newPage){
		newPage = new scrapbook.Page();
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

scrapbook.Scrapbook.prototype.duplicatePage = function(index){
	var newPage = new scrapbook.Page();
	this.getPage(index).layers.forEach(function(layer){
		newPage.layers.push(new scrapbook.Layer({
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

scrapbook.Scrapbook.prototype.removePage = function(pageIndex){
	this.pages.all = this.pages.reject(function(page){
		return page.index === pageIndex;
	});
	this.pages.forEach(function(page){
		if(page.index > pageIndex){
			page.index --;
		}
	})
};

scrapbook.Scrapbook.prototype.toJSON = function(){
	return {
		_id:this._id,
		title: this.title,
		subTitle: this.subTitle,
		coverColor: this.coverColor,
		icon: this.icon,
		pages: this.pages.all,
		userFolderId: this.userFolderId
	};
}
scrapbook.Scrapbook.prototype.save = function(cb, sendNotification){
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

scrapbook.Scrapbook.prototype.trash = function(){
	http().put('/scrapbook/' + this._id + '/trash').done(function(){
		model.myScrapbooks.scrapbooks.sync();
		model.trash.scrapbooks.sync();
	});
};

scrapbook.Scrapbook.prototype.create = function(cb){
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

scrapbook.Scrapbook.prototype.removeIcon = function(){
	this.icon = undefined;
	this.trigger('change');
};

scrapbook.UserFolder.prototype.api = {
	post: '/scrapbook/folder',
	put: '/scrapbook/folder/:_id',
	delete: '/scrapbook/folder/:_id'
};

scrapbook.UserFolder.prototype.toJSON = function(){
	return {
		title: this.title
	}
};

scrapbook.UserFolder.prototype.empty = function(){
	model.myScrapbooks.scrapbooks.inUserFolder(this).forEach(function(scrapbook){
		scrapbook.userFolderId = undefined;
		scrapbook.save();
		scrapbook.trash();
	});
};

model.build = function(){
	this.makeModels(scrapbook);

	this.myScrapbooks = new scrapbook.Folder({
		name: 'myScrapbooks',
		get: '/scrapbook/list/listOwner'
	});
	this.sharedScrapbooks = new scrapbook.Folder({
		name: 'sharedScrapbooks',
		get: '/scrapbook/list/listShared'
	});
	this.trash = new scrapbook.Folder({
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
	                content.title = content.title + idiom.translate('copy.title');
	                var postObj = {
	                    title: content.title,
	                    subTitle: content.subTitle,
	                    icon: content.icon,
						userFolderId: content.userFolderId,
						pages: content.pages,
						ownerId: content.owner.userId
	                };

	                if (copyInRoot) {
	                    postObj.userFolderId = undefined;
	                }

	                http().postJson('/scrapbook/copy/' + item.data._id, postObj).done(function(reply){
	                    model.myScrapbooks.sync();
	                    model.myScrapbooks.scrapbooks.one('change', function(){
	                        if(typeof callback === 'function'){
	                            callback();
							}
							notify.info('copy.done');
	                    });
					}.bind(this))
					.error(function(){
						notify.error("copy.error");
					});
	            });
	        });
	    };
	};

	this.sharedScrapbooks.copyInMyScrapbooks = copyScrapbooks(true);
	this.myScrapbooks.copyInMyScrapbooks = copyScrapbooks(false);
	this.myScrapbooks.collection(scrapbook.UserFolder, {
		sync: '/scrapbook/folder/list/all',
		removeSelection: function(){
			Collection.prototype.removeSelection.call(this);
		}
	});
	this.myScrapbooks.scrapbooks.inUserFolder = function(userFolder){
		return this.filter(function(scrapbook){
			return (!userFolder && !scrapbook.userFolderId) || (userFolder && userFolder._id === scrapbook.userFolderId);
		});
	};
};
