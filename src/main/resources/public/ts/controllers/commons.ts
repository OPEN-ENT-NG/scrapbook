import { IObjectGuardDelegate, Shareable, Rights, EditTrackingEvent } from "entcore";

export type PageLock = {
    ownerId: string
    ownerName: string
}

export type PageModel = {
    lastUpdate:Date
    layers: LayersModel
    index: number;
    background: string;
    backgroundColor: string;
    hasChanged(since:Date):boolean;
    version: number;
    id: string;
    lock: PageLock;
}
export type PagesModel = {
    all:PageModel[]
    lastUpdate:Date
    length(): number
    filter(cb: (p: PageModel) => boolean): PageModel[]
    forEach(cb: (p: PageModel, index: number) => void): void
}
export type ScrapBookModel = Shareable & IObjectGuardDelegate & {
    _id: string;
    coverColor: string;
    pageIndex: number;
    pages: PagesModel
    lastUpdate:Date
    lastReset:Date
    rights: Rights<ScrapBookModel>
    trackingEvent: EditTrackingEvent;
    get(): void
    removeIcon(): void
    on(event: string, cb: () => void): void
    getPage(index: number): PageModel
    duplicatePage(index: number): Promise<PageModel>
    removePage(index: number): Promise<void>
    trigger(event: string): void
    newPage(): Promise<PageModel>
    save(cb?, errorCb?): Promise<void>
    startPageModification(pageIndex: number, onKeepAliveInterrupted: ((reloadPage:boolean) => any), force?:boolean): Promise<void>
    endPageModification(pageIndex: number): Promise<void>
    savePage(pageIndex: number, ignoreLock?: boolean): Promise<void>
    createNewPage(pageIndex: number): Promise<void>
    savePageOrder(): Promise<void>
    doSavePage(page: PageModel): Promise<any>
    handlePageUpsertResponse(error: any, resolve, reject, onLockLost: (reloadPage:boolean) => void)
    startKeepAlive(pageIndex, onKeepAliveInterrupted: ((errorMsg:string, reloadPage:boolean) => any)): void
    _doKeepAlive(pageIndex, onKeepAliveInterrupted: ((errorMsg:string, reloadPage:boolean) => any)): void
	stopKeepAlive(): void
    onLayerRemoved(): void;


    toJSON(): {
        _id:string,
        title: string,
        subTitle: string,
        coverColor: string,
        icon: string
        pages: PageModel[]
    }
    hasChanged(since:Date):boolean
}
export type LayerModel = {
    lastUpdate:Date
    h:number
    w:number
    media:{
        lastUpdate?:Date
        type:string,
        src?:string
    }
    hasChanged(since:Date):boolean
}
export type LayersModel = {
    lastUpdate:Date
    all:LayerModel[]
    addLayer(layer: LayerModel): void
    remove(layer: LayerModel): void
    moveToTop(layer: LayerModel): void
}