# MediQueue - AI-Powered Hospital Queue and Appointment Platform

MediQueue is a microservices-based hospital appointment and patient triage platform built using Java and Spring Boot. It helps manage patient-related operations, appointment prioritization, and notifications through separate services.

It also integrates Groq to analyze patient-reported symptoms and generate AI-assisted severity recommendations.

## Features

- Microservices architecture with three independent services.
- API Gateway for centralized request routing.
- JWT-based authentication and request validation.
- Role-based access for three user roles.
- Eureka for service discovery.
- REST APIs for patient and appointment-related operations.
- AI-powered symptom analysis using Groq.
- Severity-based appointment priority recommendations.
- PostgreSQL for data storage.
- Flyway for database migrations.

## Tech Stack

- Java
- Spring Boot
- Spring Cloud Gateway
- Netflix Eureka
- Spring Security
- JWT
- PostgreSQL
- Spring Data JPA
- Flyway
- Groq
- Maven

## Architecture

MediQueue consists of three microservices:

### 1. Patient Service
Handles patient-related operations and patient data management.

### 2. Triage Service
Processes patient-reported symptoms and integrates with Groq to generate severity-based appointment priority recommendations.

### 3. Notification Service
Handles notification-related operations.

### API Gateway

The API Gateway acts as the entry point for incoming requests. It validates JWT tokens and routes requests to the appropriate microservice.

### Service Discovery

Eureka allows microservices to register themselves and discover other services.

## How It Works

1. A client sends a request through the API Gateway.
2. The gateway validates the JWT token.
3. The request is routed to the appropriate microservice.
4. The Patient Service handles patient-related operations.
5. The Triage Service analyzes reported symptoms using Groq and generates a priority recommendation.
6. The Notification Service handles notification workflows.
7. Eureka supports service registration and discovery.

## Getting Started

### Prerequisites

- Java
- Maven
- PostgreSQL
- Groq API key

### Database Configuration

Configure your PostgreSQL database connection in the application configuration.

### Groq Configuration

Configure your Groq API key in the application configuration or environment variables.

Keep your API keys and database credentials private. Do not commit them to GitHub.

### Run the Application

Start the Eureka Server first, followed by the three microservices and the API Gateway.

Run each Spring Boot service from its respective project directory:

```bash
mvn spring-boot:run
```

## Concepts Covered

- Microservices architecture
- API Gateway pattern
- Service discovery
- JWT authentication and authorization
- REST API development
- PostgreSQL and database migrations
- Inter-service communication
- External API integration
- AI-assisted symptom analysis

## Future Improvements

- Centralized logging and monitoring
- Distributed tracing
- Circuit breakers and fault tolerance
- Docker-based deployment
- Improved service resilience
