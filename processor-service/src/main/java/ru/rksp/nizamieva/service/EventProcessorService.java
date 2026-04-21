package ru.rksp.nizamieva.service;

import com.clickhouse.jdbc.ClickHouseDataSource;
import org.springframework.amqp.rabbit.annotation.RabbitListener;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import ru.rksp.nizamieva.dto.EventDto;
import ru.rksp.nizamieva.entity.RawEvent;
import ru.rksp.nizamieva.repository.RawEventRepository;

import java.sql.Connection;
import java.sql.PreparedStatement;
import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;
import java.util.Properties;

@Service
public class EventProcessorService {

    @Autowired
    private RawEventRepository rawEventRepository;

    @Value("${clickhouse.datasource.url}")
    private String clickHouseUrl;

    @Value("${clickhouse.datasource.username:}")
    private String clickHouseUsername;

    @Value("${clickhouse.datasource.password:}")
    private String clickHousePassword;

    private static final DateTimeFormatter CLICKHOUSE_FORMATTER = DateTimeFormatter.ofPattern("yyyy-MM-dd HH:mm:ss");

    @RabbitListener(queues = "events.raw")
    @Transactional
    public void processEvent(EventDto eventDto) {
        RawEvent rawEvent = new RawEvent();
        rawEvent.setФиоСотрудника(eventDto.getФиоСотрудника());
        rawEvent.setНомерПропуска(eventDto.getНомерПропуска());
        rawEvent.setРезультатПроверки(eventDto.getРезультатПроверки());
        rawEvent.setДатаСобытия(eventDto.getДатаСобытия());

        rawEventRepository.saveAndFlush(rawEvent);
    }

    public void saveCountToClickHouse(long count) {
        String now = LocalDateTime.now().format(CLICKHOUSE_FORMATTER);

        Properties props = new Properties();
        if (clickHouseUsername != null && !clickHouseUsername.isBlank()) {
            props.setProperty("user", clickHouseUsername);
        }
        if (clickHousePassword != null && !clickHousePassword.isBlank()) {
            props.setProperty("password", clickHousePassword);
        }

        try {
            ClickHouseDataSource dataSource = new ClickHouseDataSource(clickHouseUrl, props);
            try (Connection conn = dataSource.getConnection();
                 PreparedStatement ps = conn.prepareStatement(
                         "INSERT INTO `агрегаты_событий_пропусков` (`дата_и_время_записи`, `количество_записей`) VALUES (?, ?)")) {
                ps.setString(1, now);
                ps.setLong(2, count);
                ps.executeUpdate();
            }
        } catch (Exception e) {
            throw new RuntimeException("Failed to write aggregate to ClickHouse", e);
        }
    }
}

