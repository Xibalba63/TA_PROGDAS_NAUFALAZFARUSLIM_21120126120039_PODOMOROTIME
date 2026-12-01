package com.mahasiswa.pomodoro;

import javafx.animation.Animation;
import javafx.animation.KeyFrame;
import javafx.animation.Timeline;
import javafx.application.Application;
import javafx.geometry.Insets;
import javafx.geometry.Pos;
import javafx.scene.Scene;
import javafx.scene.control.Alert;
import javafx.scene.control.Button;
import javafx.scene.control.Label;
import javafx.scene.control.ProgressBar;
import javafx.scene.control.TextField;
import javafx.scene.layout.GridPane;
import javafx.scene.layout.HBox;
import javafx.scene.layout.VBox;
import javafx.stage.Stage;
import javafx.util.Duration;

/**
 * Aplikasi Pomodoro Timer sederhana.
 * Alur: Fokus -> Istirahat Pendek -> Fokus -> ... -> (setelah 1 siklus) Istirahat Panjang
 */
public class PomodoroTime extends Application {

    // Tiga fase dalam teknik Pomodoro
    private enum Fase {
        FOKUS("Waktunya Fokus Belajar", "#e74c3c"),
        ISTIRAHAT_PENDEK("Istirahat Pendek", "#27ae60"),
        ISTIRAHAT_PANJANG("Istirahat Panjang", "#2980b9");

        final String nama;
        final String warna;

        Fase(String nama, String warna) {
            this.nama = nama;
            this.warna = warna;
        }
    }

    // ===== Komponen tampilan =====
    private TextField inputFokus = new TextField("25");
    private TextField inputPendek = new TextField("5");
    private TextField inputPanjang = new TextField("15");
    private TextField inputSesi = new TextField("4");

    private Label labelFase = new Label("Atur waktu lalu tekan Mulai");
    private Label labelWaktu = new Label("25:00");
    private Label labelInfo = new Label("Sesi selesai: 0 | Siklus selesai: 0");
    private ProgressBar progressBar = new ProgressBar(0);

    private Button tombolMulai = new Button("Mulai");
    private Button tombolReset = new Button("Reset");
    private Button tombolLewati = new Button("Lewati");

    // ===== Data / logika =====
    private Timeline timeline;          // pemanggil tiap 1 detik
    private Fase faseSekarang = Fase.FOKUS;
    private int sisaDetik = 0;          // sisa waktu fase ini
    private int totalDetik = 0;         // total waktu fase ini (untuk progress bar)
    private int sesiSelesai = 0;        // jumlah sesi fokus yang sudah selesai
    private int siklusSelesai = 0;      // jumlah siklus (sesi + istirahat panjang) selesai
    private boolean sudahDimulai = false;

    // Nilai setting yang sudah dibaca dari input (dalam menit)
    private int menitFokus, menitPendek, menitPanjang, sesiPerSiklus;

    @Override
    public void start(Stage stage) {
        // --- Form input ---
        GridPane form = new GridPane();
        form.setHgap(10);
        form.setVgap(8);
        form.addRow(0, new Label("Waktu belajar (menit)"), inputFokus);
        form.addRow(1, new Label("Istirahat pendek (menit)"), inputPendek);
        form.addRow(2, new Label("Istirahat panjang (menit)"), inputPanjang);
        form.addRow(3, new Label("Sesi per siklus"), inputSesi);

        // --- Label & progress ---
        labelFase.setStyle("-fx-font-size: 18px; -fx-font-weight: bold;");
        labelWaktu.setStyle("-fx-font-size: 64px; -fx-font-weight: bold;");
        progressBar.setPrefWidth(300);

        // --- Tombol ---
        tombolReset.setDisable(true);
        tombolLewati.setDisable(true);
        HBox barisTombol = new HBox(10, tombolMulai, tombolLewati, tombolReset);
        barisTombol.setAlignment(Pos.CENTER);

        // --- Timeline: jalan tiap 1 detik ---
        timeline = new Timeline(new KeyFrame(Duration.seconds(1), e -> tick()));
        timeline.setCycleCount(Animation.INDEFINITE);

        // --- Aksi tombol ---
        tombolMulai.setOnAction(e -> aksiMulaiJeda());
        tombolReset.setOnAction(e -> aksiReset());
        tombolLewati.setOnAction(e -> pindahFase());

        VBox root = new VBox(15, form, labelFase, labelWaktu, progressBar, barisTombol, labelInfo);
        root.setAlignment(Pos.CENTER);
        root.setPadding(new Insets(20));

        stage.setTitle("Pomodoro Timer");
        stage.setScene(new Scene(root, 400, 520));
        stage.show();
    }

    // Tombol Mulai / Jeda / Lanjut
    private void aksiMulaiJeda() {
        if (timeline.getStatus() == Animation.Status.RUNNING) {
            // Sedang jalan -> jeda
            timeline.pause();
            tombolMulai.setText("Lanjut");
            return;
        }

        if (!sudahDimulai) {
            // Pertama kali: baca & cek input dulu
            if (!bacaInput()) {
                return;
            }
            sudahDimulai = true;
            setInputDisabled(true);
            tombolReset.setDisable(false);
            tombolLewati.setDisable(false);
            sesiSelesai = 0;
            siklusSelesai = 0;
            mulaiFase(Fase.FOKUS);
        }

        timeline.play();
        tombolMulai.setText("Jeda");
    }

    // Tombol Reset: kembali ke awal
    private void aksiReset() {
        timeline.stop();
        sudahDimulai = false;
        setInputDisabled(false);
        tombolMulai.setText("Mulai");
        tombolReset.setDisable(true);
        tombolLewati.setDisable(true);
        sesiSelesai = 0;
        siklusSelesai = 0;
        progressBar.setProgress(0);
        labelFase.setText("Atur waktu lalu tekan Mulai");
        labelFase.setStyle("-fx-font-size: 18px; -fx-font-weight: bold;");
        labelWaktu.setText(String.format("%02d:00", parseAman(inputFokus.getText())));
        perbaruiInfo();
    }

    // Dipanggil tiap 1 detik
    private void tick() {
        sisaDetik--;
        tampilkanWaktu();

        if (sisaDetik <= 0) {
            bunyi();
            pindahFase();
        }
    }

    // Menentukan fase berikutnya
    private void pindahFase() {
        if (faseSekarang == Fase.FOKUS) {
            sesiSelesai++;
            // Kalau sesi sudah mencapai jumlah per siklus -> istirahat panjang
            if (sesiSelesai % sesiPerSiklus == 0) {
                mulaiFase(Fase.ISTIRAHAT_PANJANG);
            } else {
                mulaiFase(Fase.ISTIRAHAT_PENDEK);
            }
        } else {
            if (faseSekarang == Fase.ISTIRAHAT_PANJANG) {
                siklusSelesai++; // 1 siklus lengkap selesai
            }
            mulaiFase(Fase.FOKUS);
        }
        perbaruiInfo();
    }

    // Menyiapkan satu fase baru
    private void mulaiFase(Fase fase) {
        faseSekarang = fase;
        int menit = switch (fase) {
            case FOKUS -> menitFokus;
            case ISTIRAHAT_PENDEK -> menitPendek;
            case ISTIRAHAT_PANJANG -> menitPanjang;
        };
        totalDetik = menit * 60;
        sisaDetik = totalDetik;

        labelFase.setText(fase.nama);
        labelFase.setStyle("-fx-font-size: 18px; -fx-font-weight: bold; -fx-text-fill: " + fase.warna + ";");
        labelWaktu.setStyle("-fx-font-size: 64px; -fx-font-weight: bold; -fx-text-fill: " + fase.warna + ";");
        tampilkanWaktu();
    }

    private void tampilkanWaktu() {
        int menit = sisaDetik / 60;
        int detik = sisaDetik % 60;
        labelWaktu.setText(String.format("%02d:%02d", menit, detik));
        progressBar.setProgress(1.0 - (double) sisaDetik / totalDetik);
    }

    private void perbaruiInfo() {
        labelInfo.setText("Sesi selesai: " + sesiSelesai + " | Siklus selesai: " + siklusSelesai);
    }

    // Membaca dan memvalidasi input pengguna
    private boolean bacaInput() {
        try {
            menitFokus = Integer.parseInt(inputFokus.getText().trim());
            menitPendek = Integer.parseInt(inputPendek.getText().trim());
            menitPanjang = Integer.parseInt(inputPanjang.getText().trim());
            sesiPerSiklus = Integer.parseInt(inputSesi.getText().trim());
        } catch (NumberFormatException ex) {
            tampilkanError("Semua input harus berupa angka bulat.");
            return false;
        }

        if (menitFokus <= 0 || menitPendek <= 0 || menitPanjang <= 0 || sesiPerSiklus <= 0) {
            tampilkanError("Semua angka harus lebih besar dari 0.");
            return false;
        }
        return true;
    }

    private int parseAman(String teks) {
        try {
            return Integer.parseInt(teks.trim());
        } catch (NumberFormatException ex) {
            return 25;
        }
    }

    private void setInputDisabled(boolean nonaktif) {
        inputFokus.setDisable(nonaktif);
        inputPendek.setDisable(nonaktif);
        inputPanjang.setDisable(nonaktif);
        inputSesi.setDisable(nonaktif);
    }

    private void tampilkanError(String pesan) {
        Alert alert = new Alert(Alert.AlertType.WARNING);
        alert.setTitle("Input tidak valid");
        alert.setHeaderText(null);
        alert.setContentText(pesan);
        alert.showAndWait();
    }

    // Bunyi "beep" saat fase berganti
    private void bunyi() {
        java.awt.Toolkit.getDefaultToolkit().beep();
    }

    public static void main(String[] args) {
        launch(args);
    }
}