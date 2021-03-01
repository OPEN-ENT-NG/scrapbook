import { _, Rights, httpPromisy, trackingService } from 'entcore';
import * as rx from "rxjs";
import { http, notify, model as baseModel, Collection, idiom, BaseModel } from 'entcore';
import { LayerModel, PageModel, ScrapBookModel } from '../controllers/commons';

interface ScrapbookModelModel extends BaseModel{
	myScrapbooks: any;
	sharedScrapbooks: any;
	trash: any;
	build: any;
}

const model = baseModel as ScrapbookModelModel;
const drawzoneW = 790, drawzoneH = 575;
const onScrapbookChanges = new rx.Subject();
function createPropertyFromExample<T>(example:T, updateProperty="lastUpdate"):T{
	const object:any = {};
	for(const name in example){
		Object.defineProperty(object,name, {
			get: function(){
				return object["_" + name];
			},
			set: function(value){
				onScrapbookChanges.next(this);
				object[updateProperty] = new Date();
				return object["_" + name] =  value;
			}
		})
		object[name] = example[name];
	}
	return object;
}
function createProperty(object: any, name:string, updateProperty="lastUpdate"){
	Object.defineProperty(object,name, {
		get: function(){
			return object["_" + name];
		},
		set: function(value){
			onScrapbookChanges.next(this);
			object[updateProperty] = new Date();
			return object["_" + name] =  value;
		}
	})
	return object;
}

function createProperties(object: any, names:string[], updateProperty="lastUpdate"){
	names.forEach(name=>createProperty(object,name,updateProperty));
	return object;
}

function createPropertiesFromExample<T>(object: any, names:string[], example:T, updateProperty="lastUpdate"){
	names.forEach(name=>{
		createProperty(object,name,updateProperty);
		if(example) object[name] = example[name];
	});
	return object;
}

export const scrapbook = {
	Layer: function(type){
		const self :LayerModel = this;
		createProperties(self,["x","y","z","w","h","media"]);
		if(typeof type === 'string'){
			self.media = createPropertyFromExample({
				type: type
			});
			if(type === 'text'){
				self.h = 200;
				self.w = 330;
			}
		}
		else if(typeof type === 'object'){
			if(!type.z){
				type.z = 0;
			}
			this.updateData(type);
		}
		self.hasChanged = function(since:Date){
			if(self.lastUpdate > since) return true;
			else if(self.media && self.media.lastUpdate > since) return true;
			return false;
		}
	},
	Page: function(data?){
		const self :PageModel = this;
		createPropertiesFromExample(self,["background", "backgroundColor", "index","layers"], data);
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
				this.lastUpdate = new Date();
				onScrapbookChanges.next(this);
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

		self.hasChanged = function(since:Date){
			if(self.lastUpdate > since) return true;
			for(const layer of self.layers.all){
				if(layer.hasChanged(since)) return true;
			}
			return false;
		}
	},
	Scrapbook: function(data?){
		const self :ScrapBookModel = this;
		createPropertiesFromExample(self,["title","subTitle","coverColor","icon","pages"], data)
		self.rights = new Rights(self)
		Object.defineProperty(self, "myRights",{
			get : function(){
				return self.rights.myRights;
			},set:function(m){
				self.rights.myRights = m;
			}
		})
		this.collection(scrapbook.Page, {});
		if(data){
			if(!self.pageIndex){
				self.pageIndex = 0;
			}

			if(data._id){

			}
			if(data.pages){
				this.pages.load(data.pages);
			}
		}

		this.behaviours("scrapbook");
		self.hasChanged = function(since:Date){
			if(self.lastUpdate > since) return true;
			for(const page of self.pages.all){
				if(page.hasChanged(since)) return true;
			}
			return false;
		}
		self.guardObjectReset = function(){
			self.lastUpdate = new Date();
			self.lastReset = new Date();
		}
		self.guardObjectIsDirty = function() {
			return self.hasChanged(self.lastReset);
		}
		self.guardOnUserConfirmNavigate = function(canNavigate){
			if(canNavigate && self.hasChanged(self.lastReset)){
				self.trackingEvent.onCancel();
			}
		}
		self.lastReset = new Date();//set reset date
		self.trackingEvent =trackingService.trackEdition({resourceId:self._id, resourceUri:`/scrapbook/${self._id || 'new'}`}); 
		self.trackingEvent.disabled = true;//enable only in edit mode
		//listen changes
		onScrapbookChanges.subscribe(()=>{
			if(self.hasChanged(self.lastReset)){
				self.trackingEvent.onStart(true);
			}
		})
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
		pages: this.pages.all
	};
}
scrapbook.Scrapbook.prototype.save = function(cb, errorCb){
	var content = {
		title: this.title,
		subTitle: this.subTitle,
		coverColor: this.coverColor,
		icon: this.icon,
		pages: this.pages.all
	};
	const promise = httpPromisy().putJson('/scrapbook/' + this._id, content).then(function(){
		if(typeof cb === 'function'){
			cb();
		}
	}, function() {
		if(typeof errorCb === 'function'){
			errorCb();
		}
	});
	return promise;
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

	this.myScrapbooks.collection(scrapbook.UserFolder, {
		sync: '/scrapbook/folder/list/all',
		removeSelection: function(){
			Collection.prototype.removeSelection.call(this);
		}
	});
};
