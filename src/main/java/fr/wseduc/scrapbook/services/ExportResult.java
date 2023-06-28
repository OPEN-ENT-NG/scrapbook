package fr.wseduc.scrapbook.services;

public class ExportResult {
    private Boolean status;
    private String path;

    public ExportResult(Boolean status, String path) {
        this.status = status;
        this.path = path;
    }

    public Boolean getStatus() {
        return status;
    }

    public void setStatus(Boolean status) {
        this.status = status;
    }

    public String getPath() {
        return path;
    }

    public void setPath(String path) {
        this.path = path;
    }
}
