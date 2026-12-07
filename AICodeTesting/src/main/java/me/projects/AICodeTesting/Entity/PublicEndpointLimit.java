package me.projects.AICodeTesting.Entity;

import jakarta.persistence.*;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;
import me.projects.AICodeTesting.Models.Status;

@Entity
@Table(name = "\"PUBLIC_ENDPOINT_LIMIT\"")
@Getter
@Setter
@NoArgsConstructor
public class PublicEndpointLimit {
    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;
    @Column(name = "IP_ADDRESS",nullable = false)
    private String ipAddress;
    @Column(name = "ENDPOINT",nullable = false)
    private String endpoint;
    @Column(name = "HEADCOUNT",nullable = false)
    private Integer headcount;
    @Column(name = "STATUS",nullable = false)
    @Enumerated(value = EnumType.STRING)
    private Status status;
}
