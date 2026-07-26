@component @gym-crm
Feature: Gym CRM authentication and permissions

  @registration @login
  Scenario: A trainee registers and logs in
    Given a valid trainee registration request
    When the client registers the trainee
    Then the response status is 201
    And registration credentials and a token are returned
    When the registered trainee logs in with the issued credentials
    Then the response status is 200
    And login returns a JWT token

  @registration @negative
  Scenario: Invalid trainee registration is rejected
    Given a trainee registration request with a blank first name
    When the client registers the trainee
    Then the response status is 400

  @security @trainee-profile @negative
  Scenario: Protected endpoint rejects an unauthenticated client
    When an unauthenticated client requests a protected trainee profile
    Then the response status is 401

  @security @trainer-profile @negative
  Scenario: A trainee cannot access a trainer-only endpoint
    Given a valid trainee registration request
    When the client registers the trainee
    Then the response status is 201
    When the trainee requests a trainer-only profile
    Then the response status is 403
