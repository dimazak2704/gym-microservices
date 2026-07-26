@integration
Feature: Training workload integration

  Background:
    Given a registered trainee and trainer

  @positive
  Scenario: A created training updates the trainer workload
    When the trainee creates a 75 minute training for July 2026
    Then GymCRM responds with status 201
    And the workload service eventually reports 75 minutes for July 2026

  @negative @validation
  Scenario: An invalid training is rejected before publishing an event
    When the trainee creates a 0 minute training for July 2026
    Then GymCRM responds with status 400
    And no workload is created for the trainer

  @negative @security
  Scenario: An unauthenticated request cannot create a training
    When the same training is submitted without authentication
    Then GymCRM responds with status 401
    And no workload is created for the trainer
