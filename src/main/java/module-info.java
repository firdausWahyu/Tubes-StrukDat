module org.example.minisearchengine {
    requires javafx.controls;
    requires javafx.fxml;

    requires org.controlsfx.controls;
    requires org.kordamp.ikonli.javafx;

    opens com.minisearchengine to javafx.fxml;
    opens com.minisearchengine.controller to javafx.fxml;
    exports com.minisearchengine;
}