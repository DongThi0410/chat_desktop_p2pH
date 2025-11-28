module com.example.udpsocket {
    requires javafx.controls;
    requires javafx.fxml;
    requires java.desktop;
    requires javafx.web;
    requires java.sql;


    opens com.example.udpsocket to javafx.fxml;
    exports com.example.udpsocket;
    exports com.example.udpsocket.server;
    opens com.example.udpsocket.server to javafx.fxml;
    exports com.example.udpsocket.model;
    opens com.example.udpsocket.model to javafx.fxml;
    exports com.example.udpsocket.helpers;
    opens com.example.udpsocket.helpers to javafx.fxml;
}