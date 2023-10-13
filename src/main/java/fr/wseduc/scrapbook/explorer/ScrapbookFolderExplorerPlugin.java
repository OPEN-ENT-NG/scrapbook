package fr.wseduc.scrapbook.explorer;

import fr.wseduc.scrapbook.Scrapbook;
import io.vertx.core.logging.Logger;
import io.vertx.core.logging.LoggerFactory;
import org.entcore.common.explorer.IExplorerFolderTree;
import org.entcore.common.explorer.impl.ExplorerFolderTreeMongo;

public class ScrapbookFolderExplorerPlugin extends ExplorerFolderTreeMongo {


    public static final String TYPE = IExplorerFolderTree.FOLDER_TYPE;
    public static final String COLLECTION = Scrapbook.SCRAPBOOK_FOLDER_COLLECTION;
    static Logger log = LoggerFactory.getLogger(fr.wseduc.scrapbook.explorer.PagesExplorerPlugin.class);

    public ScrapbookFolderExplorerPlugin(final ScrapbookExplorerPlugin plugin) {
        super(plugin, plugin.getMongoClient());
    }

    @Override
    protected String getCollectionName() { return COLLECTION; }

    @Override
    protected String getCreatedAtColumn() {
        return "created";
    }


}
