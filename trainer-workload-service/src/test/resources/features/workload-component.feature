@component @workload
Feature: Trainer workload event processing

  @messaging @positive
  Scenario: An ADD event creates a monthly workload summary
    Given the trainer has no workload summary
    When an ADD workload event with duration 60 is received
    Then a monthly workload summary with duration 60 is saved

  @messaging @negative
  Scenario: A DELETE event for an unknown trainer is ignored
    Given the trainer has no workload summary
    When a DELETE workload event with duration 60 is received
    Then no workload summary is saved

  @workload-endpoint @security @negative
  Scenario: Workload summary rejects an unauthenticated client
    When an unauthenticated client requests a workload summary
    Then the workload response status is 401

  @workload-endpoint @validation @negative
  Scenario: Workload summary rejects an invalid month
    Given a valid workload access token
    When the authenticated client requests workload month 13
    Then the workload response status is 400
