package tn.esprit.challengehub.probleme.messaging;

import org.springframework.amqp.core.Binding;
import org.springframework.amqp.core.BindingBuilder;
import org.springframework.amqp.core.Queue;
import org.springframework.amqp.core.TopicExchange;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

@Configuration
class ProblemeRabbitConfig {
    @Bean
    TopicExchange problemExchange() {
        return new TopicExchange(ProblemeEventPublisher.EXCHANGE);
    }

    @Bean
    Queue problemEventsQueue() {
        return new Queue(ProblemeEventPublisher.QUEUE);
    }

    @Bean
    Binding problemEventsBinding(Queue problemEventsQueue, TopicExchange problemExchange) {
        return BindingBuilder.bind(problemEventsQueue).to(problemExchange).with("problem.*");
    }
}
