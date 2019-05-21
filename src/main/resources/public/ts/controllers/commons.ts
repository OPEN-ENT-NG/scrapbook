export type PageModel = {
    layers: LayersModel
    index: number;
    background: string;
    backgroundColor: string;
}
export type PagesModel = {
    length(): number
    filter(cb: (p: PageModel) => boolean): PageModel[]
    forEach(cb: (p: PageModel, index: number) => void): void
}
export type ScrapBookModel = {
    coverColor: string;
    pageIndex: number;
    pages: PagesModel
    get(): void
    removeIcon(): void
    on(event: string, cb: () => void): void
    getPage(index: number): PageModel
    duplicatePage(index: number): PageModel
    removePage(index: number): void
    trigger(event: string): void
    newPage(): PageModel
    save(): void
    toJSON(): {
        _id:string,
        title: string,
        subTitle: string,
        coverColor: string,
        icon: string
        pages: PageModel[],
        userFolderId: string
    }
}
export type LayerModel = {

}
export type LayersModel = {
    addLayer(layer: LayerModel): void
    remove(layer: LayerModel): void
    moveToTop(layer: LayerModel): void
}