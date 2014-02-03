function Layer(type){
	this.media = {
		type: type
	};
	if(type === 'text'){
		this.h = 200;
		this.w = 330;
	}
}

Layer.prototype.upload = function(type, file){
	this.media.type = type;
	var formData = new FormData();
	formData.append('file', file);

	http().postFile('/workspace/document?application=scrapbook&name=' + file.name,  formData, {
			requestName: 'scrapbook-' + this.id
		})
		.done(function(e){
			this.updateData({
				media: {
					type: type,
					src: '/workspace/document/' + e._id
				}
			});
		}.bind(this))
};

Layer.prototype.uploadImage = function(image){
	this.upload('image', image);
};

Layer.prototype.uploadAudio = function(file){
	this.upload('audio', file);
};

function Scrapbook(data){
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
		}
	});

	if(data){
		this.title = data.name.split('.json')[0];
		http().get('/workspace/document/' + data._id).done(function(content){
			this.icon = content.icon;
			if(content.layers){
				this.layers.load(content.layers);
			}
		}.bind(this))
	}
}

Scrapbook.prototype.save = function(){
	//Scrapbook will be saved as blob in workspace
	var content = {
		title: this.title,
		subTitle: this.subTitle,
		icon: this.icon,
		layers: _.map(this.layers.all, function(layer){
			return {
				x: layer.x,
				y: layer.y,
				w: layer.w,
				h: layer.h,
				media:{
					type: layer.media.type,
					src: layer.media.src
				}
			}
		})
	};
	var blob = new Blob([JSON.stringify(content)], { type: 'application/json', icon: content.icon });
	var form = new FormData();
	form.append('blob', blob, content.title + '.json');
	http().putFile('/workspace/document/' + this._id,  form);
};

Scrapbook.prototype.create = function(){
	//Scrapbook will be saved as blob in workspace
	var content = {
		title: this.title,
		subTitle: this.subTitle,
		icon: this.icon
	};
	var blob = new Blob([JSON.stringify(content)], { type: 'application/json', icon: content.icon });
	var form = new FormData();
	form.append('blob', blob, content.title + '.json');
	http().postFile('/workspace/document',  form).done(function(e){
		http().put('/workspace/documents/move/' + e._id + '/scrapbooks').done(function(){
			model.myScrapbooks.sync();
		}.bind(this));
	}.bind(this));
};

Scrapbook.prototype.setIcon = function(){
	var form = new FormData();
	form.append('file', this.image[0]);
	http().postFile('/workspace/document?app=scrapbook', form).done(function(icon){
		this.icon = '/workspace/document/' + icon._id;
		this.trigger('change');
	}.bind(this));
};

function Folder(api){
	this.updateData(api);

	this.collection(Scrapbook, {
		sync: function(){
			http().get(api.get).done(function(data){
				this.load(data);
			}.bind(this))
		},
		toTrash: function(){
			this.selection().forEach(function(scrapbook){
				http().put('/workspace/document/trash/' + scrapbook._id);
			});
			this.removeSelection();
		}
	});
}


model.build = function(){
	this.makeModels([Scrapbook, Layer, Folder]);
	this.myScrapbooks = new Folder({
		get: '/workspace/documents/scrapbooks'
	});
	this.sharedScrapbooks = new Folder({
		get: '/workspace/documents?filter=shared'
	});
	this.trash = new Folder({
		get: '/workspace/documents/Trash?filter=owner'
	});
	this.scrapbook = new Scrapbook();

	this.myScrapbooks.sync();
};