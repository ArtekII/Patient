package patient.messaging;

import com.rabbitmq.client.AMQP;
import com.rabbitmq.client.Channel;
import com.rabbitmq.client.Connection;
import com.rabbitmq.client.ConnectionFactory;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.util.concurrent.TimeoutException;

public final class PatientCreatedPublisher {

    private final ConnectionFactory factory;
    private final String queueName;

    public PatientCreatedPublisher(
            String host,
            int port,
            String virtualHost,
            String username,
            String password,
            String queueName) {

        this.factory = new ConnectionFactory();
        factory.setHost(host);
        factory.setPort(port);
        factory.setVirtualHost(virtualHost);
        factory.setUsername(username);
        factory.setPassword(password);
        factory.setConnectionTimeout(5_000);

        this.queueName = queueName;
    }

    public void publish(int patientId)
            throws IOException, TimeoutException, InterruptedException {

        if (patientId <= 0) {
            throw new IllegalArgumentException(
                "L'identifiant du patient doit être positif."
            );
        }

        try (Connection connection = factory.newConnection();
             Channel channel = connection.createChannel()) {

            // File durable, partagée entre producteur et consommateur.
            channel.queueDeclare(
                queueName,
                true,   // conservée après redémarrage de RabbitMQ
                false,  // non exclusive à cette connexion
                false,  // pas de suppression automatique
                null
            );

            // Demander une confirmation de réception par RabbitMQ.
            channel.confirmSelect();

            String message = "{\"patientId\":" + patientId + "}";

            AMQP.BasicProperties properties =
                new AMQP.BasicProperties.Builder()
                    .contentType("application/json")
                    .contentEncoding("UTF-8")
                    .deliveryMode(2) // message persistant
                    .build();

            // L'exchange par défaut dirige vers la file portant ce nom.
            channel.basicPublish(
                "",
                queueName,
                properties,
                message.getBytes(StandardCharsets.UTF_8)
            );

            // Attendre au maximum 5 secondes la confirmation du broker.
            channel.waitForConfirmsOrDie(5_000);
        }
    }
}