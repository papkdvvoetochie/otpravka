package org.dvvoetochie.otpravka;

import org.eclipse.paho.client.mqttv3.*;

import java.util.UUID;
import java.nio.file.*;
import java.util.Scanner;
import javax.sound.sampled.AudioSystem;
import javax.swing.*;
import java.io.File;
import javax.sound.sampled.*;
import java.awt.Font;

public class Main {

    private static final String log_info = "INFO - ";
    private static final String log_error = "ERROR - ";
    private static final String user_name = System.getProperty("user.name");
    private static final String assets_path = "assets/";
    private static final String broker = "tcp://test.mosquitto.org:1883";
    private static String room = "chat/exampleroom";
    private static String name = "user_";
    private static String nick = "";
    private static JTextArea chat_area;

    private static void init() throws Exception {
        final String[] chars = {"q", "w", "e", "r", "t", "y", "u", "i", "o", "p", "a", "s", "d", "f", "g", "h", "j", "k", "l", "z", "x", "c", "v", "b", "n", "m", "G", "J", "Q", "O", "Z", "M", "U"};
        if (Files.notExists(Paths.get("config")))
            Files.createDirectory(Paths.get("config"));

        for (int i = 0; i < 12; i++) {
            name += chars[(int) Math.floor(Math.random() * 33)];
        }

        if (name.length() <= 26) {
            Files.writeString(Paths.get("config/name.txt"), name);
        }
    }

    private static void play_sound(final String name) {
        final String final_path = assets_path + name;

        try {
            File sound = new File(final_path);
            Clip sound_clip = AudioSystem.getClip();
            sound_clip.open(AudioSystem.getAudioInputStream(sound));
            sound_clip.start();
        } catch (Exception ex) {
            System.err.println(log_error + ex.getMessage());
        }
    }

    private static void sys_notification(final String type, final String text) {
        if (type.equalsIgnoreCase("log")) {
            System.out.println(log_info + text);
            try {
                chat_area.append(text + "\n");
            } catch (Exception xe) {
                System.err.println(log_error + xe.getMessage());
            }
        }
        else if (type.equalsIgnoreCase("error")) {
            System.err.println(log_error + text);
            try {
                chat_area.append(text + "\n");
            } catch (Exception xe) {
                System.err.println(log_error + xe.getMessage());
            }
        }
    }

    public static void main(String[] args) throws Exception {
        chat_area = new JTextArea();

        try {
            init();
        } catch (Exception e) {
            sys_notification("error", e.getMessage());
            System.exit(0);
        }

        String client_id = UUID.randomUUID().toString();
        System.out.println(client_id + " " + name);

        sys_notification("log", "Подключение...");

        MqttClient client = new MqttClient(broker, client_id);
        MqttConnectOptions options = new MqttConnectOptions();
        options.setCleanSession(true);

        JFrame frame = new JFrame("ОтпраVка – " + room);
        frame.setVisible(true);
        frame.setSize(600, 600);
        frame.setLayout(null);
        frame.setResizable(false);
        frame.setDefaultCloseOperation(JFrame.EXIT_ON_CLOSE);
        frame.setLocationRelativeTo(null);
        frame.setIconImage(new ImageIcon(assets_path + "icon.png").getImage());

        JButton connect_to = new JButton("Подключится");
        JTextArea room_area = new JTextArea(room);
        JTextArea last_rooms = new JTextArea();
        JTextArea message_area = new JTextArea();
        JScrollPane chat_area_scroll = new JScrollPane(chat_area);
        JScrollPane last_rooms_scroll = new JScrollPane(last_rooms);
        JButton send_button = new JButton("↪");

        frame.add(connect_to);
        frame.add(room_area);
        frame.add(last_rooms_scroll);
        frame.add(chat_area_scroll);
        frame.add(message_area);
        frame.add(send_button);

        room_area.setBounds(15, 15, 140, 20);
        connect_to.setBounds(15 , 40, 140, 20);
        last_rooms_scroll.setBounds(15, 70, 140, 475);
        last_rooms.setBounds(15, 70, 140, 475);
        chat_area_scroll.setBounds(185, 15, 370, 470);
        message_area.setBounds(185, 490, 310, 50);
        send_button.setBounds(504, 490, 50, 50);

        last_rooms.setEditable(false);
        chat_area.setEditable(false);
        chat_area.setFont(new Font(chat_area.getFont().getName(), Font.PLAIN, 15));

        client.setCallback(new MqttCallback() {
            @Override
            public void messageArrived(String topic, MqttMessage message) {
                String msg = new String(message.getPayload());
                System.out.println(msg);
                SwingUtilities.invokeLater(() -> {
                    chat_area.append(msg + "\n");
                });

                frame.requestFocus();
            }

            @Override
            public void connectionLost(Throwable cause) {
                sys_notification("error", "Связь потеряна");
                JOptionPane.showMessageDialog(frame, "Связь потеряна", "Ошибка", JOptionPane.ERROR_MESSAGE);
            }

            @Override
            public void deliveryComplete(IMqttDeliveryToken token) {
                play_sound("upload.pcm.wav");
            }
        });

        client.connect(options);
        sys_notification("log", "Подключено");

        client.subscribe(room);

        connect_to.addActionListener(e -> {
            final String area_text = room_area.getText();

            if (area_text != null || area_text != "" || area_text != "chat/") {
                last_rooms.append("\n" + room);
                room = room_area.getText();

                try {
                    sys_notification("log", "Подключение...");
                    client.subscribe(room);
                    sys_notification("log", "Подключено");
                } catch (Exception xe) {
                    System.err.println(log_error + xe.getMessage());
                    sys_notification("error", "Не удалось подключится. "+ xe.getMessage());
                }
            } else {
                JOptionPane.showMessageDialog(frame, "Правильный формат комнаты: chat/?", "Ошибка", JOptionPane.ERROR_MESSAGE);
            }
        });

        send_button.addActionListener(ex -> {
            String message = message_area.getText();
            String payload = name + ": " + message;

            if (!(message.equals(""))) {
                MqttMessage msg = new MqttMessage(payload.getBytes());
                msg.setQos(0);

                try {
                    client.publish(room, msg);
                    message_area.setText("");
                } catch (Exception xe) {
                    sys_notification("error", xe.getMessage());
                }
            } else if (message.trim().isEmpty() || message.equals("")) {
                JOptionPane.showMessageDialog(frame, "Сообщение не должно быть пустым", "Ошибка", JOptionPane.ERROR_MESSAGE);
            }
        });

        new Timer(100, e -> {
            frame.setTitle("ОтпраVка – " + room);
        }).start();

        new Thread (() -> {
            Scanner input = new Scanner(System.in);
            int i = 0;

            while (i == 1) {
                System.out.print("> ");
                String line = input.nextLine();

                String payload = name + ": " + line;
                MqttMessage message = new MqttMessage(payload.getBytes());
                message.setQos(0);

                try {
                    client.publish(room, message);
                } catch (Exception xe) {
                    sys_notification("error", xe.getMessage());
                }
            }
        }).start();
    }
}