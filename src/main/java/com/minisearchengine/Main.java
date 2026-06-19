package com.minisearchengine;

import javafx.application.Application;
import javafx.fxml.FXMLLoader;
import javafx.scene.Parent;
import javafx.scene.Scene;
import javafx.stage.Stage;

public class Main extends Application {

    @Override
    public void start(Stage primaryStage) throws Exception {

        // Load layout utama
        FXMLLoader loader = new FXMLLoader(
                getClass().getResource("/com/minisearchengine/MainView.fxml")
        );

        Parent root = loader.load();

        // Buat scene
        Scene scene = new Scene(root, 1100, 700);

        // Pasang stylesheet
        scene.getStylesheets().add(
                getClass().getResource("/com/minisearchengine/styles.css")
                        .toExternalForm()
        );

        // Konfigurasi stage
        primaryStage.setTitle("Mini Search Engine");

        primaryStage.setMinWidth(900);
        primaryStage.setMinHeight(600);

        // TAMBAHKAN INI
        primaryStage.setMaximized(true);

        // atau pakai ini jika ingin fullscreen total
        // primaryStage.setFullScreen(true);

        primaryStage.setScene(scene);
        primaryStage.show();
    }

    public static void main(String[] args) {
        launch(args);
    }
}