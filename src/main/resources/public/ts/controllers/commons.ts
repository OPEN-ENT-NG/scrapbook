import { IObjectGuardDelegate, Shareable, Rights, EditTrackingEvent } from "entcore";
export type PageModel = {
    lastUpdate:Date
    layers: LayersModel
    index: number;
    background: string;
    backgroundColor: string;
    hasChanged(since:Date):boolean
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
    duplicatePage(index: number): PageModel
    removePage(index: number): void
    trigger(event: string): void
    newPage(): PageModel
    save(cb?, errorCb?): Promise<void>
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