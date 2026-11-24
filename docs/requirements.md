## Declared Tech Stack
* **Backend Language & Framework:** Java (Spring Boot)
* **Database:** PostgreSQL
* **Containerization & CI/CD:** Docker, Docker Compose, GitHub Actions

## Team & Phase 1 Role Leads (Section 7)
| Phase 1 Role | Assigned Lead(s)               |
| :--- |:-------------------------------|
| **Requirements & Product Lead** | Mariam, Abdelaziz, Kamel, Ziad |
| **Quality & DevOps Lead** | Abdelaziz, Mariam              |
| **Architecture Lead** | Mariam, Abdelaziz, Ziad        |
# PayLink Requirements

## 1. Problem Summary

PayLink is a company in Egypt whose customers pay utility bills (electricity, water, mobile, and internet) from a digital wallet, through its mobile app and through agents (small shops with a PayLink terminal). PayLink charges a service fee on each payment, pays commission to agents, and holds customers' money in wallets, so a customer must never be charged twice or charged for a payment the biller never received. The project is a new backend that is correct with money, easy to extend with new billers, and ready to handle the busiest day of the month.

A payment involves a bill inquiry, fee calculation, fraud and limit checks, holding the funds, calling the biller, confirmation, notification, and nightly reconciliation. Wallet balances (Available and Held) are computed from Ledger entries, and every payment follows a defined lifecycle. PayLink integrates with ElectroCo, AquaCo, and TopUpNet, with NetCo batch integration optional.

## 2. Stakeholders

| Stakeholder | Role |
|---|---|
| Customer (registered or unregistered) | Registers, manages a wallet, tops up, views billers, inquires about and pays bills, receives notifications, and requests refunds. An unregistered customer can have a bill paid through an Agent. |
| Agent | Receives cash for wallet top-ups, pays bills on behalf of customers through the Agent Terminal, earns commission, and can request commission settlement. |
| Admin | Manages billers and services, edits fee and payment limit configuration, and views daily totals and reconciliation reports. US #24 also uses the term "AdminSystem". |
| Support Employee / Support team | Searches payments, blocks and unblocks accounts, reviews velocity-rule cases and reconciliation discrepancies, and approves or rejects refund requests. |
| Finance team | Reviews an Agent's Ledger records and calculates the commission due upon a settlement request. |
| PayLink (company) | Maintains Agent terminal operational balances, processes recharges, and transfers approved commission amounts. |
| System (PayLink System) | Processes payments, maintains the Ledger, enforces rules and limits, sends notifications, reconciles, and writes audit records. |
| Biller (External Biller) | Provides bill information and processes payment requests. |
| ElectroCo | Biller integrated with PayLink; provides immediate confirmation. |
| AquaCo | Biller integrated with PayLink; provides a 2–4 second XML confirmation. |
| TopUpNet | Biller integrated with PayLink; returns an initial "accepted" acknowledgment and completes through an asynchronous callback. |
| NetCo | Optional biller with batch (daily CSV) integration. |
| External notification providers (SMS, push, and email) | Deliver notifications sent by the Notifications module. |
| Developer / Team | Integrates new billers and updates biller integrations; adds unit tests to meet coverage targets. |

## 3. User Stories

### US #1: Registration

- **Story ID:** US #1
- **Priority:** Must
- **Actors:** Customer, System

**User Story**

> As a Customer I would like to be able to register in PayLink by providing my email, phone number, and password, and if accepted, entering my first name and last name So, I have a registered account with a basic verification level and a 5,000 EGP daily payment limit to pay utility bills from a digital wallet

#### Acceptance Criteria

**Scenario 1: Customer enters Valid Data**

- **Given** an unregistered customer submits registration details
- **When** the Accounts and Wallet module processes the registration
- **Then** the customer account is registered with a basic verification level and a daily payment limit of 5,000 EGP

**Scenario 2: Customer enters Invalid Data**

- **Given** an unregistered customer submits an email, phone number, or password that is not accepted
- **When** the Accounts and Wallet module checks the initial registration fields
- **Then** the customer does not proceed to enter their first and last name and registration does not complete

### US #2: Customer Verification Upgrade

- **Story ID:** US #2
- **Priority:** Should
- **Actors:** Customer, System

**User Story**

> AS a customer, I would like my verification level to be upgraded from Basic to Verified, So that my daily payment limit increases from 5,000 EGP to 30,000 EGP when paying utility bills through my digital wallet.

#### Acceptance Criteria

**Scenario 1: Upgrade via Mobile Application Payment Usage**

- **Given** a customer has a Basic verification level with a daily payment limit of 5,000 EGP
- **When** the customer makes all their payments through the PayLink mobile application
- **Then** the system upgrades the customer's verification level from Basic to Verified and updates their daily payment limit to 30,000 EGP.

**Scenario 2: Upgrade via Exceeding the Basic Account Limit More Than 5 Times**

- **Given** a customer has a Basic verification level with a daily payment limit of 5,000 EGP
- **When** the customer exceeds/breaks their Basic account daily payment limit of 5,000 EGP more than 5 times
- **Then** the system upgrades the customer's verification level from Basic to Verified and updates their daily payment limit to 30,000 EGP.

**Scenario 3: Neither Upgrade Condition Met**

- **Given** a customer has a Basic verification level with a daily payment limit of 5,000 EGP
- **When** the customer neither makes all their payments through the PayLink mobile application nor exceeds their Basic account limit more than 5 times (5 or fewer times)
- **Then** the customer remains at the Basic verification level, and their daily payment limit stays at 5,000 EGP.

### US #3: Wallet Balance and Transaction History

- **Story ID:** US #3
- **Priority:** Must
- **Actors:** Customer, System

**User Story**

> As a customer, I would like to view my wallet's Available Balance and Held Balance as well as my transaction history, So that I can see the money currently available in my wallet, the money reserved for unconfirmed payments, and my history of money movements in EGP.

#### Acceptance Criteria

**Scenario 1: Viewing Available Balance and Held Balance Separately**

- **Given** an authenticated Customer has a wallet in the Accounts and Wallet module whose balances are computed from its Ledger entries
- **When** the Customer requests to view their wallet balance
- **Then** the System displays the Customer's Available Balance (money currently available) and Held Balance (money reserved for payments that are not yet confirmed) as two separate values in EGP, belonging exclusively to that Customer, without performing any money movement or modifying any Ledger entries.

**Scenario 2: Viewing Transaction History**

- **Given** an authenticated Customer has a wallet in the Accounts and Wallet module
- **When** the Customer requests to view their transaction history
- **Then** the System displays the transaction history belonging exclusively to that Customer's wallet, without performing any money movement or creating any new Ledger entries.

### US #4: Wallet Top-Up

- **Story ID:** US #4
- **Priority:** Must
- **Actors:** Customer, System, Agent

**User Story**

> As a customer, I would like to top up my digital wallet in EGP using either a simulated card or cash through an Agent, So that my wallet's Available Balance increases and I have funds ready to pay utility bills.

#### Acceptance Criteria

**Scenario 1: Successful Wallet Top-Up Using a Simulated Card**

- **Given** an authenticated Customer has a wallet in the Accounts and Wallet module
- **When** the Customer submits a valid top-up amount in EGP using a simulated card and the payment is confirmed
- **Then** the System records a corresponding CREDIT Ledger Entry for the top-up amount and increases the Customer's Available Balance in EGP, while keeping Held Balance separate and unchanged.

**Scenario 2: Successful Wallet Top-Up Using Agent Cash**

- **Given** a customer has a wallet in the Accounts and Wallet module and pays cash through an Agent for a wallet top-up
- **When** the Agent cash top-up is completed and confirmed
- **Then** the System records the successful top-up in the Ledger and increases the Customer's Available Balance in EGP by the top-up amount, while keeping Held Balance separate and unchanged.

**Scenario 3: Wallet Balance Consistency and Ledger Entry Creation After Top-Up**

- **Given** a customer initiates a wallet top-up via Simulated Card or Agent Cash
- **When** the simulated card operation fails or the top-up is not confirmed
- **Then** the System does not reflect a successful top-up in the wallet, creates no top-up balance increase Ledger entry, and leaves the Customer's Available Balance and Held Balance unchanged.

**Scenario 4: Unsuccessful or Unconfirmed Top-Up Attempt**

- **Given** a customer initiates a wallet top-up via Simulated Card or Agent Cash
- **When** the simulated card operation fails or the top-up is not confirmed
- **Then** the System does not reflect a successful top-up in the wallet, creates no top-up balance increase Ledger entry, and leaves the Customer's Available Balance and Held Balance unchanged.

### US #5: Wallet Ledger Management

- **Story ID:** US #5
- **Priority:** Must
- **Actors:** System

**User Story**

> As a System, I would like to create a corresponding Ledger Entry for every wallet balance change and compute wallet balances directly from the Ledger, So that the Ledger serves as the single source of truth and both Available Balance and Held Balance remain accurate and consistent across all financial operations.

#### Acceptance Criteria

**Scenario 1: Creating a Ledger Entry Whenever a Wallet Balance Changes**

- **Given** a customer wallet exists in the Accounts and Wallet module
- **When** a financial operation (such as a wallet top-up, bill payment, payment hold, payment completion, or refund) causes a change to the wallet's Available Balance or Held Balance
- **Then** the System creates a corresponding Ledger Entry recording that financial movement in the Ledger.

**Scenario 2: Computing the Available Balance from the Ledger Entries**

- **Given** a customer wallet has recorded Ledger Entries in the Accounts and Wallet module
- **When** the System determines or updates the wallet's Available Balance
- **Then** the Available Balance is computed directly from the wallet's Ledger Entries as the source of truth, and the System does not directly overwrite or manually modify the Available Balance.

**Scenario 3: Computing the Held Balance from the Ledger Entries**

- **Given** a customer wallet has recorded Ledger Entries in the Accounts and Wallet module
- **When** the System determines or updates the wallet's Held Balance
- **Then** the Held Balance is computed directly from the wallet's Ledger Entries separately from the Available Balance, and the System does not directly overwrite or manually modify the Held Balance.

**Scenario 4: Ensuring No Balance Change Occurs Without a Corresponding Ledger Entry**

- **Given** a financial operation attempts to modify a wallet's Available Balance or Held Balance
- **When** a corresponding Ledger Entry is not created in the Ledger
- **Then** the System ensures that no balance change occurs on either the Available Balance or the Held Balance, keeping the wallet balances consistent with the Ledger.

### US #6: Manage Billers and Services

- **Story ID:** US #6
- **Priority:** Must
- **Actors:** Admin

**User Story**

> As an Admin, I would like to add, edit, and disable billers and services in the Biller Catalog, So that the catalog remains accurate and only active billers and services are available for new customer bill payments.

#### Acceptance Criteria

**Scenario 1: Admin Successfully Adds a Biller**

- **Given** an Admin is accessing the Biller Catalog module
- **When** the Admin submits valid information to add a new biller
- **Then** the system adds the new biller to the Biller Catalog.

**Scenario 2: Admin Successfully Adds a Service**

- **Given** an Admin is accessing the Biller Catalog module and an existing biller is available
- **When** the Admin submits valid information to add a new service for that biller
- **Then** the system adds the new service to the Biller Catalog.

**Scenario 3: Admin Successfully Edits an Existing Biller**

- **Given** an Admin is accessing the Biller Catalog module and a biller exists in the catalog
- **When** the Admin updates the existing biller's information with valid data
- **Then** the system saves the updated biller information in the Biller Catalog.

**Scenario 4: Admin Successfully Edits an Existing Service**

- **Given** an Admin is accessing the Biller Catalog module and a service exists in the catalog
- **When** the Admin updates the existing service's information with valid data
- **Then** the system saves the updated service information in the Biller Catalog.

**Scenario 5: Admin Successfully Disables a Biller**

- **Given** an Admin is accessing the Biller Catalog module and an active biller exists in the catalog
- **When** the Admin disables the biller
- **Then** the system updates the biller's status to disabled in the Biller Catalog so that it is no longer available for new customer payment transactions.

**Scenario 6: Admin Successfully Disables a Service**

- **Given** an Admin is accessing the Biller Catalog module and an active service exists in the catalog
- **When** the Admin disables the service
- **Then** the system updates the service's status to disabled in the Biller Catalog so that it is no longer available for new customer payment transactions.

**Scenario 7: Disabled Biller or Service Unavailable for New Customer Payment Transactions**

- **Given** a biller or service is disabled in the Biller Catalog
- **When** a customer attempts to initiate a new payment transaction using that disabled biller or service
- **Then** the system prevents the disabled biller or service from being used for the new customer payment transaction.

**Scenario 8: Management Action Attempted on Non-Existent Records**

- **Given** an Admin is accessing the Biller Catalog module
- **When** the Admin attempts to edit or disable a biller or service that does not exist in the Biller Catalog (or add a service to a biller that does not exist)
- **Then** the system rejects the action without altering the Biller Catalog and indicates that the target record was not found.

### US #7: View Billers and Required Fields

- **Story ID:** US #7
- **Priority:** Must
- **Actors:** Customer, System

**User Story**

> As a Customer I would like to view the list of available billers and see the specific input fields required by each biller or service, So that I know what information I need to provide before starting the bill payment process.

#### Acceptance Criteria

**Scenario 1: Customer Views the List of Available Billers**

- **Given** active billers exist in the Biller Catalog module
- **When** a customer requests to view the list of billers
- **Then** the System retrieves the catalog data from the Biller Catalog and displays the list of available billers to the Customer.

**Scenario 2: Customer Selects a Biller/Service and Sees Required Input Fields**

- **Given** an available biller and its available service in the Biller Catalog have defined required input fields
- **When** a customer selects that biller or service
- **Then** the System displays the specific input fields required by that biller or service, allowing each biller or service to present its own distinct required fields.

**Scenario 3: Disabled Billers and Unavailable Services Are Not Displayed or Selectable**

- **Given** one or more billers or services are marked as disabled in the Biller Catalog
- **When** a customer views the list of billers or attempts to select a service
- **Then** the System does not display any disabled billers or disabled services as available options and prevents the Customer from selecting any unavailable service.

**Scenario 4: Customer Identifies Required Information Before Continuing to Payment**

- **Given** a customer has selected an available biller and service
- **When** the System presents the biller and service details prior to starting the payment process
- **Then** the Customer can clearly identify all input fields required for that biller or service before continuing to payment, without initiating any payment operation.

### US #8: Bill Inquiry

- **Story ID:** US #8
- **Priority:** Must
- **Actors:** Customer, System, Biller

**User Story**

> As a Customer I would like to run a bill inquiry for a selected biller and service and see the bill amount, applicable fee, and total amount, So that I can review the full payable cost before deciding whether to pay the bill.

#### Acceptance Criteria

**Scenario 1: Customer Requests a Bill Inquiry for a Selected Biller/Service**

- **Given** a customer has selected an available biller and service and provides the required inquiry input details
- **When** the Customer requests a bill inquiry
- **Then** the System sends the inquiry request to the relevant Biller via the Biller Integration module without initiating a payment or deducting any balance from the Customer's wallet.

**Scenario 2: System Retrieves Bill Information and Calculates Fee**

- **Given** a customer has initiated a bill inquiry for a selected biller and service
- **When** the Biller returns the bill information and the System retrieves the Bill Amount via Biller Integration and calculates any applicable Fee via Fees and Commissions
- **Then** the System computes the Total Amount as Bill Amount + Fee and prepares the inquiry details for the Customer.

**Scenario 3: Customer Views Bill Amount, Fee, and Total Amount**

- **Given** the System has retrieved the bill information and computed the Total Amount
- **When** the bill inquiry result is displayed to the Customer
- **Then** the Customer can clearly see the Bill Amount (the original amount requested by the Biller), the Fee (any applicable fee calculated by the System), and the Total Amount (Bill Amount + Fee).

**Scenario 4: Customer Reviews Total Cost Before Deciding to Pay**

- **Given** the Customer is viewing the displayed Bill Amount, Fee, and Total Amount from a completed bill inquiry
- **When** the Customer reviews the total cost prior to confirming a payment
- **Then** the Customer can review the full payable amount before deciding whether to proceed to payment (handled separately in Payment Processing), and the Customer loses no wallet balance during the inquiry.

**Scenario 5: Handling Inquiry Failure or Unavailable Biller Response**

- **Given** a customer requests a bill inquiry for a selected biller and service
- **When** the Biller is unavailable, does not respond, or the inquiry fails
- **Then** the System handles the failure without displaying a confirmed Total Amount, informs the Customer that the bill inquiry could not be completed and leaves the Customer's wallet balance unchanged.

### US #9: Pay Bill from Wallet

- **Story ID:** US #9
- **Priority:** Must
- **Actors:** Customer, System, Biller

**User Story**

> As a customer, I would like to pay a utility bill from my digital wallet after confirming the payment, So that my bill is paid through the biller and my wallet balance and ledger entries accurately reflect the transaction

#### Acceptance Criteria

**Scenario 1: Successful Bill Payment from Wallet**

- **Given** a customer has a wallet in the Accounts and Wallet module with sufficient Available Balance and has completed any required bill inquiry
- **When** the Customer confirms the payment and the System initiates the payment (Initiated) in Payment Processing, holds funds if applicable (FundsHeld), sends the payment request to the Biller (SentToBiller) via Biller Integration, and receives a successful payment result from the Biller
- **Then** the System transitions the payment status to Completed, creates a corresponding Ledger Entry for the wallet balance change and updates the Customer's wallet balance from the Ledger without directly overwriting the balance

**Scenario 2: Insufficient Available Balance**

- **Given** a customer has a wallet in the Accounts and Wallet module whose Available Balance is less than the required bill payment amount
- **When** the Customer attempts to pay the bill from their wallet
- **Then** the System prevents the payment from completing, does not complete a payment request with the Biller, creates no payment Ledger Entry, and leaves the Customer's wallet balance unchanged.

**Scenario 3: Payment Failure from Biller**

- **Given** a customer has confirmed a bill payment with sufficient Available Balance and the System has sent the payment request to the Biller (SentToBiller) via Biller Integration
- **When** the Biller rejects or fails to process the payment
- **Then** the System handles the failure according to the payment lifecycle by transitioning the payment state to Failed, does not mark the payment as Completed, and ensures any wallet balance adjustment follows the Ledger rule

**Scenario 4: Payment Status Update Accuracy**

- **Given** a bill payment is processed through the Payment Processing lifecycle (Initiated, FundsHeld when applicable, SentToBiller)
- **When** the System updates the final payment status based on the Biller outcome
- **Then** the payment is marked as Completed only when the Biller confirms successful payment processing, and any unsuccessful payment (such as Failed or Unknown) is never marked as Completed.

### US #10: Idempotent Payment Requests

- **Story ID:** US #10
- **Priority:** Must
- **Actors:** Customer, System

**User Story**

> As a customer, I would like repeated payment requests submitted with the same Idempotency Key to return the original payment result without executing the payment again, So that I am protected from duplicate payments, double wallet deductions, and duplicate ledger entries if a payment request is sent more than once.

#### Acceptance Criteria

**Scenario 1: Execute Payment for a New Idempotency Key**

- **Given** a customer submits a bill payment request with a new Idempotency Key that has not been processed before
- **When** the System receives the payment request in the Payment Processing module
- **Then** the System executes the payment operation through the payment lifecycle and records the resulting payment outcome associated with that Idempotency Key.

**Scenario 2: Return Original Result for an Existing Idempotency Key**

- **Given** a payment request with a specific Idempotency Key has already been processed by the System
- **When** the Customer submits a repeated payment request using that same Idempotency Key
- **Then** the System returns the original recorded payment result associated with that Idempotency Key and does not execute the payment operation again.

**Scenario 3: Prevent Duplicate Financial Effects for an Existing Idempotency Key**

- **Given** a payment request with a specific Idempotency Key has already been processed and any resulting wallet balance movement was recorded in the Ledger
- **When** the System receives a repeated payment request with the same Idempotency Key
- **Then** the System does not deduct the Customer's wallet balance again, creates no duplicate Ledger Entries, and produces no duplicate financial effects.

### US #11: Payment Lifecycle Management

- **Story ID:** US #11
- **Priority:** Must
- **Actors:** Customer, System, Biller

**User Story**

> As a System, I would like to enforce the defined payment states and allow only the valid state transitions, So that every payment remains in exactly one valid state throughout its lifecycle, invalid transitions are prevented, and wallet holds and refunds remain consistent with the ledger.

#### Acceptance Criteria

**Scenario 1: Payment Starts in Initiated State**

- **Given** a customer submits a bill payment request from their wallet
- **When** the System creates the payment record in Payment Processing
- **Then** the payment starts in exactly one state, which is Initiated.

**Scenario 2: Allowed Transitions from Initiated (FundsHeld or Rejected Only)**

- **Given** a payment is currently in the Initiated state
- **When** fraud checks pass and the Customer's wallet has sufficient available funds
- **Then** the System transitions the payment from Initiated to FundsHeld and records the corresponding wallet hold in the Ledger
- **And when** a fraud check fails or the wallet has insufficient available funds
- **Then** the System transitions the payment from Initiated to Rejected, and no other transition from Initiated is permitted.

**Scenario 3: Allowed Transition from FundsHeld (SentToBiller Only)**

- **Given** a payment is currently in the FundsHeld state
- **When** the System sends the payment request to the Biller via Biller Integration
- **Then** the System transitions the payment from FundsHeld to SentToBiller, and no other transition from FundsHeld is permitted

**Scenario 4: Allowed Transitions from SentToBiller (Completed, Failed, or Unknown Only)**

- **Given** a payment is currently in the SentToBiller state
- **When** the Biller confirms the payment
- **Then** the System transitions the payment from SentToBiller to Completed
- **And When** the Biller refuses the payment
- **Then** the System transitions the payment from SentToBiller to Failed
- **And when** no answer is received from the Biller within the configured timeout
- **Then** the System transitions the payment from SentToBiller to Unknown, and no other transition from SentToBiller is permitted.

**Scenario 5: Allowed Transitions from Unknown (Completed or Failed Only, Never Automatic Refund)**

- **Given** a payment is currently in the Unknown state
- **When** the Biller later confirms the payment through a Callback, Retry, or Settlement file
- **Then** the System transitions the payment from Unknown to Completed
- **And When** the Biller later refuses the payment or reconciliation finds no payment
- **Then** the System transitions the payment from Unknown to Failed
- **And** the System never assumes Unknown means Failed, never refunds an Unknown payment automatically, and never transitions Unknown directly to Refunded.

**Scenario 6: Allowed Transition from Failed (Refunded Only)**

- **Given** a payment is currently in the Failed state
- **When** the System releases the held amount back to the Customer's wallet
- **Then** the System transitions the payment from Failed to Be Refunded and no other transition from Failed is permitted.

**Scenario 7: Final States Cannot Transition to Another State**

- **Given** a payment is in one of the final states (Completed, Rejected, or Refunded)
- **When** any event or action attempts to transition the payment to another state
- **Then** the System rejects the transition and keeps the payment permanently in its current final state.

**Scenario 8: Invalid or Skipped Transitions Are Rejected**

- **Given** a payment is in any valid lifecycle state
- **When** an event or operation attempts any transition not explicitly allowed (such as skipping FundsHeld or SentToBiller, or moving backward in the lifecycle)
- **Then** the System rejects the invalid transition, leaves the payment in its single current state, and performs no unauthorized wallet or ledger change.

### US #12: Hold and Release Payment Funds

- **Story ID:** US #12
- **Priority:** Must
- **Actors:** Customer, System, Biller

**User Story**

> As a customer, I would like my payment funds to be held in my wallet before the biller is called and released back to my available balance if the payment fails. So that my funds are safely reserved during biller processing and I do not lose money if the payment fails.

#### Acceptance Criteria

**Scenario 1: Successful Funds Holding**

- **Given** a customer initiates a bill payment in the Initiated state and has sufficient Available Balance in their wallet
- **When** the System processes the funds hold in Accounts and Wallet prior to calling the Biller
- **Then** the System moves the required payment amount from Available Balance to Held Balance, creates the corresponding Ledger Entries without directly overwriting wallet balances, and transitions the payment state to FundsHeld

**Scenario 2: Biller Call Only After Successful Funds Holding**

- **Given** a bill payment is in Payment Processing
- **When** the required payment amount has been successfully held and the payment state is FundsHeld
- **Then** the System sends the payment request to the Biller via Biller Integration and transitions the payment state to SentToBiller;
- **And** the System never calls the Biller before the funds hold succeeds.

**Scenario 3: Funds Release After Payment Failure**

- **Given** a bill payment had its funds held (FundsHeld), was sent to the Biller (SentToBiller), and has transitioned to Failed
- **When** the System executes the funds release for the failed payment
- **Then** the System releases the held amount so that Available Balance is restored, Held Balance is decreased by the released amount, corresponding Ledger Entries are recorded, and the payment transitions to Refunded without leaving funds permanently held

**Scenario 4: Insufficient Available Balance**

- **Given** a customer initiates a bill payment in the Initiated state and their Available Balance is less than the required payment amount
- **When** the System checks Available Balance prior to holding funds
- **Then** the System does not move any amount to Held Balance, creates no hold Ledger Entries, does not call the Biller, and transitions the payment to Rejected.

**Scenario 5: Unknown Payment Result Does Not Automatically Release Fund**

- **Given** a bill payment is in SentToBiller with funds held in Held Balance and the Biller response becomes Unknown
- **When** the System updates the payment status to Unknown
- **Then** the System does not automatically treat the payment as Failed and does not release the held funds back to Available Balance solely because the result is Unknown.

### US #13: Payment Timeout and Status Re-Query

- **Story ID:** US #13
- **Priority:** Must
- **Actors:** System, Biller

**User Story**

> As a System I want a payment that times out while awaiting a biller response to transition to Unknown and be re-queried according to the configured retry rules, So that the payment's true outcome can be resolved accurately without prematurely treating an uncertain payment as failed or releasing held funds.

#### Acceptance Criteria

**Scenario 1: Payment Transitions to Unknown Upon Timeout Without Releasing Held Funds**

- **Given** a payment withheld funds is in the SentToBiller state awaiting a response from the Biller
- **When** the payment times out without receiving a response within the configured timeout period
- **Then** Payment Processing transitions the payment status to Unknown, does not treat the payment as Failed or Completed, and keeps the payment funds held in Accounts and Wallet without releasing them.

**Scenario 2: Re-Querying Existing Payment According to Retry Rules**

- **Given** a payment is in the Unknown state due to a timeout
- **When** the System executes the payment status re-query according to the configured retry rules
- **Then** Payment Processing requests a status check for that existing payment through Biller Integration without creating a new payment transaction.

**Scenario 3: Re-Query Confirms Successful Payment**

- **Given** a payment is in the Unknown state and is re-queried according to the retry rules
- **When** the Biller confirms during re-query that the payment succeeded
- **Then** Payment Processing transitions the payment status from Unknown to Completed without creating a new payment transaction.

**Scenario 4: Re-Query Confirms Failed Payment**

- **Given** a payment is in the Unknown state and is re-queried according to the retry rules
- **When** the Biller confirms during re-query that the payment failed or was refused
- **Then** Payment Processing transitions the payment status from Unknown to Failed, enabling the held funds to be released back to the customer's wallet with corresponding ledger entries

**Scenario 5: Re-Query Outcome Remains Undetermined**

- **Given** a payment is in the Unknown state and is re-queried according to the retry rules
- **When** the re-query still does not receive a definitive confirmation of success or failure from the Biller
- **Then** Payment Processing keeps the payment in the Unknown state, does not treat it as Failed or Completed, and does not release the held funds.

### US #14: Asynchronous TopUpNet Callback Handling and Duplicate Prevention

- **Story ID:** US #14
- **Priority:** Must
- **Actors:** System, TopUpNet

**User Story**

> As a System, I want to accept asynchronous callbacks from TopUpNet and ignore duplicate callbacks, So that transaction outcomes are accurately updated once without causing repeated processing, unintended status changes, or duplicate wallet balance and ledger updates.

#### Acceptance Criteria

**Scenario 1: Receiving and Processing a Valid Asynchronous Callback**

- **Given** an existing transaction is awaiting or eligible for an asynchronous update from TopUpNet
- **When** TopUpNet sends a valid, first-time asynchronous callback via TopUpNet Integration
- **Then** the System accepts the callback, records that it has been processed, and updates the transaction status according to the reported outcome without assuming every callback represents a successful outcome.

**Scenario 2: Callback Handling for Payments with Held Funds or Unknown Status**

- **Given** a payment withheld funds is in progress or in the Unknown state
- **When** TopUpNet sends a valid asynchronous callback reporting the transaction's outcome
- **Then** Payment Processing updates the payment lifecycle state according to the reported outcome and Accounts and Wallet handles held funds and creates a single corresponding ledger entry only when a wallet balance change occurs.

**Scenario 3: Ignoring a Duplicate Callback**

- **Given** an asynchronous callback from TopUpNet has already been received and processed by the System
- **When** TopUpNet sends the same callback again
- **Then** the System identifies the callback as a duplicate, ignores it, and does not re-process the transaction outcome or alter the transaction's status.

**Scenario 4: Preventing Duplicate Wallet Balance Changes and Ledger Entries**

- **Given** a valid callback from TopUpNet has already resulted in a wallet balance update and corresponding ledger entry
- **When** the System receives a duplicate of that same callback
- **Then** Accounts and Wallet performs no additional wallet balance changes (to either Available Balance or Held Balance) and creates no duplicate ledger entries.

### US #15: Support Multiple Billers With Different Integration Formats

- **Story ID:** US #15
- **Priority:** Must
- **Actors:** System, Customer, Biller

**User Story**

> As a System, I want to support integration with at least three distinct billers (ElectroCo, AquaCo, and TopUpNet) using their respective request and response formats, with NetCo batch integration as optional, So that customers can pay bills across multiple external billers accurately without format differences causing incorrect payment outcomes or wallet balance discrepancies.

#### Acceptance Criteria

**Scenario 1: Selecting the Appropriate Biller-Specific Integration Format**

- **Given** a customer bill payment withheld funds is ready to be sent to a selected biller
- **When** Payment Processing coordinates with Biller Integration to communicate with the selected biller (ElectroCo, AquaCo, or TopUpNet)
- **Then** the System selects the integration format specific to that biller rather than assuming a single shared format across all billers.

**Scenario 2: Successful Integration Support for ElectroCo**

- **Given** a customer initiates a bill payment for ElectroCo and funds are held
- **When** Biller Integration formats and sends the request using ElectroCo's supported format and receives ElectroCo's response
- **Then** the System accurately interprets ElectroCo's response format, updates the payment status accordingly, and maintains wallet and ledger consistency

**Scenario 3: Successful Integration Support for AquaCo**

- **Given** a customer initiates a bill payment for AquaCo and funds are held
- **When** Biller Integration formats and sends the request using AquaCo's supported format and receives AquaCo's response
- **Then** the System accurately interprets AquaCo's response format, updates the payment status accordingly, and maintains wallet and ledger consistency

**Scenario 4: Successful Integration Support for TopUpNet (Including Asynchronous Callbacks)**

- **Given** a customer initiates a bill payment for TopUpNet and funds are held
- **When** Biller Integration interacts with TopUpNet using TopUpNet's supported format and processes any asynchronous callbacks
- **Then** the System accurately handles TopUpNet's format, ignores duplicate callbacks and updates the payment lifecycle and wallet ledger entries consistently

**Scenario 5: Format Differences Do Not Cause Incorrect Payment or Wallet Outcomes**

- **Given** ElectroCo, AquaCo, and TopUpNet each use different request and response formats
- **When** the System processes payments across all three billers
- **Then** format differences do not cause misinterpretation of payment outcomes, unintended wallet balance changes, or missing/duplicate ledger entries

**Scenario 6: Optional NetCo Batch Integration**

- **Given** specifies NetCo batch integration as optional
- **When** the System is evaluated for compliance
- **Then** supporting ElectroCo, AquaCo, and TopUpNet even if NetCo batch integration is not implemented; and if NetCo batch is included it processes payments while preserving wallet and ledger rules.

### US #16: Fee Calculation and Promotion

- **Story ID:** US #16
- **Priority:** Must
- **Actors:** System, Customer (indirectly affected by fee outcomes)

**User Story**

> As a PayLink System, I would like to calculate transaction fees according to the standard rules and active promotion period rules So that customers are charged the accurate fee before confirming payment and promotional discounts are applied only within the valid timeframe.

#### Acceptance Criteria

**Scenario 1: Normal fee calculation outside the promotion period**

- **Given** a customer initiates a bill payment transaction outside of any active promotion period,
- **When** the system calculates the transaction charges,
- **Then** the system applies the standard fee rules (including any specified fee types, rates, minimums, maximums, and rounding rules).

**Scenario 2: Fee calculation during the active promotion period**

- **Given** the current transaction date and time fall within the valid promotion start and end dates
- **When** the system calculates the transaction charges,
- **Then** the system applies the promotional fee rates or discounts

**Scenario 3: Conditional eligibility for promotional rules**

- **Given** a promotion period is active with specific eligibility conditions (such as biller type, payment channel, or transaction limits),
- **When** a customer initiates a bill payment that meets all promotional conditions,
- **Then** the promotional fee is applied;
- **And** if the transaction does not meet the promotional conditions, the standard fee rule is applied.

**Scenario 4: Automatic reversion to normal fees after promotion expiration**

- **Given** the promotion end date and time have passed,
- **when** a customer initiates a new bill payment transaction,
- **Then** the system automatically stops applying promotional discounts and calculates the fee using the standard rules

**Scenario 5: Pre-payment display of Bill Amount, Fee, and Total Amount**

- **Given** the system has calculated either the normal fee or the promotional fee for a pending bill payment,
- **When** the payment summary screen is presented to the customer prior to payment confirmation,
- **Then** the system clearly displays the separate Bill Amount, the calculated Fee, and the Total Amount (Bill Amount + Fee)

### US #17: Agent Payment and Commission

- **Story ID:** US #17
- **Priority:** Should
- **Actors:** Agent, Customer, System

**User Story**

> As an Agent, I would like to initiate and complete a bill payment on behalf of a registered or unregistered customer through the Agent Terminal, so that customers can pay their bills with agent assistance and I earn the applicable commission upon successful payment completion.

#### Acceptance Criteria

**Scenario 1: Successful agent-assisted payment for a registered customer**

- **Given** an authorized Agent is operating an Agent Terminal,
- **And** the payment is initiated on behalf of an existing, registered PayLink Customer with valid bill details,
- **When** the Agent submits the bill payment request and the External Biller confirms completion,
- **Then** the System processes the payment to Completed, records the corresponding ledger entries, and records the Agent's commission.

**Scenario 2: Successful agent-assisted payment for an unregistered customer**

- **Given** an authorized Agent is operating an Agent Terminal,
- **And** the payment is initiated on behalf of a customer who does not have a PayLink account,
- **When** the Agent submits the bill payment request with valid bill details and the External Biller confirms completion,
- **Then** the System processes the payment to Completed, records the corresponding ledger entries, and records the Agent's commission.

**Scenario 3: Commission recording on successful payment**

- **Given** an agent-assisted bill payment reaches the Completed state,
- **When** the System finalizes the transaction,
- **Then** the Agent's commission is calculated and recorded strictly according to the official Fees and Commissions rules.

**Scenario 4: No commission generated on failed or rejected payment**

- **Given** an agent-assisted bill payment transitions to Failed or Rejected,
- **When** the System updates the payment status,
- **Then** no agent commission is credited or earned for that transaction.

**Scenario 5: Adherence to the official payment lifecycle**

- **Given** an Agent submits a valid bill payment request through the Agent Terminal,
- **When** the System processes the transaction,
- **Then** the payment transitions through the official lifecycle states (Initiated → FundsHeld → SentToBiller → Completed / Failed / Unknown, or Initiated → Rejected) and respects payment idempotency, fraud check, and limit rules.

**Scenario 6: Audit logging and tracking**

- **Given** an Agent initiates, completes, or fails a bill payment on behalf of a Customer,
- **When** any payment state change, ledger movement, or commission entry occurs,
- **Then** the System records an immutable audit log entry capturing the operation details, channel/agent attribution, and outcome.

### US #18: Payment Limit Validation

- **Story ID:** US #18
- **Priority:** Must
- **Actors:** Customer, System

**User Story**

> As a Customer, I would like the system to validate my payment against the applicable single-payment and daily limits, So that payments exceeding the allowed limits are rejected with a clear reason.

#### Acceptance Criteria

**Scenario 1: Payment within single-payment and daily limits is allowed to proceed**

- **Given** a customer with an assigned verification level initiates a payment whose amount is at least 5 EGP, at most 10,000 EGP, and within the customer's remaining daily payment limit,
- **When** the Fraud Checks module validates the payment against the limits,
- **Then** the payment passes limit validation and is allowed to proceed to the next step in the payment lifecycle.

**Scenario 2: Payment exceeding the maximum single-payment limit of 10,000 EGP is rejected**

- **Given** a customer (regardless of whether their verification level is Basic or Verified, and regardless of sufficient wallet balance) initiates a single payment greater than 10,000 EGP,
- **When** the system evaluates the payment against the maximum single-payment limit,
- **Then** the payment transitions from Initiated to Rejected and is not processed.

**Scenario 3: Payment below the minimum single-payment amount of 5 EGP is rejected**

- **Given** a customer initiates a single payment with an amount less than 5 EGP,
- **When** the system evaluates the payment against the minimum single-payment rule
- **Then** the payment transitions from Initiated to Rejected with a clear reason indicating that the amount is below the minimum single-payment limit of 5 EGP.

**Scenario 4: Basic customer exceeding the daily limit of 5,000 EGP is rejected**

- **Given** a customer has a Basic verification level (daily limit of 5,000 EGP) and initiates a payment within the single-payment bounds (5 EGP to 10,000 EGP),
- **When** adding this payment causes the customer's cumulative daily payment total to exceed 5,000 EGP,
- **Then** the payment transitions from Initiated to Rejected and is not processed.

**Scenario 5: Verified customer exceeding the daily limit of 30,000 EGP is rejected**

- **Given** a customer has a Verified verification level (daily limit of 30,000 EGP) and initiates a payment within the single-payment bounds (5 EGP to 10,000 EGP),
- **When** adding this payment causes the customer's cumulative daily payment total to exceed 30,000 EGP,
- **Then** the payment transitions from Initiated to Rejected and is not processed.

**Scenario 6: Payment between 5,000 EGP and 10,000 EGP evaluated by actual verification level**

- **Given** a customer initiates a valid single payment above 5,000 EGP and up to 10,000 EGP (with zero prior daily usage),
- **When** the system checks the customer's verification level,
- **then** if the customer is Verified (daily limit 30,000 EGP), the payment passes limit validation;
- **And** if the customer is Basic (daily limit 5,000 EGP), the payment is Rejected for exceeding the Basic daily payment limit.

**Scenario 7: Rejected payment receives a clear reason identifying the violated limit**

- **Given** a payment fails limit validation
- **When** the system sets the payment status to Rejected,
- **Then** the system provides a clear, specific rejection reason identifying which limit was exceeded or violated (minimum single-payment limit, maximum single-payment limit, or verification-level daily payment limit) rather than a generic or biller failure message.

**Scenario 8: Rejected payment does not hold funds or contact the biller**

- **Given** a payment transitions from Initiated to Rejected due to a single-payment or daily limit violation,
- **When** the rejection is finalized,
- **then** no funds are held or deducted from the customer's wallet (no balance-changing ledger entry is created, and no hold is placed), and no payment request is transmitted to the biller.

### US #19: Velocity-Based Account Blocking

- **Story ID:** US #19
- **Priority:** Should
- **Actors:** Customer, System

**User Story**

> As a System, I would like to monitor the number of payments made by each account within 60 seconds, So that accounts exceeding the allowed payment frequency are automatically blocked for 10 minutes.

#### Acceptance Criteria

**Scenario 1: Account makes 5 payments within 60 seconds without triggering a block**

- **Given** a customer account is active and not currently blocked,
- **When** the account makes exactly 5 payments within a 60-second window,
- **Then** the velocity check in the Fraud Checks module passes and the account is not blocked.

**Scenario 2: Account makes more than 5 payments within 60 seconds and is automatically blocked**

- **Given** a customer account has already recorded 5 payments within the last 60 seconds,
- **when** a 6th payment is initiated from the same account within that 60-second window (exceeding 5 payments),
- **Then** the Fraud Checks module triggers an automatic velocity-based block on the account for 10 minutes.

**Scenario 3: System identifies the specific account responsible for excessive payment frequency**

- **Given** multiple customer accounts are making payments concurrently on PayLink,
- **When** one specific account exceeds 5 payments within 60 seconds,
- **Then** the system accurately attributes the payment count to that specific account and applies the 10-minute block only to that account without affecting other accounts.

**Scenario 4: Blocked account attempts another payment and is rejected with a clear reason**

- **Given** a customer account is currently under an active 10-minute velocity-based block,
- **When** the account attempts to initiate another payment before the 10- minute period expires,
- **Then** the payment is rejected with a clear reason explaining that the account is blocked, and no funds are held or sent to the biller.

**Scenario 5: Account becomes eligible to make payments after the 10-minute blocking period expires**

- **Given** a customer account was automatically blocked for 10 minutes due to a velocity violation,
- **When** the 10- minute blocking duration has elapsed and no manual block is active,
- **Then** the account is no longer blocked by the velocity restriction and becomes eligible to initiate payments again.

### US #20: Search Payment and View Full History

- **Story ID:** US #20
- **Priority:** Must
- **Actors:** Support Employee, System

**User Story**

> As a Support Employee, I would like to search for a payment using its unique reference and view its full available history, So that I can inspect the payment's lifecycle progression and related financial events to investigate customer inquiries or payment issues without modifying any records.

#### Acceptance Criteria

**Scenario 1: Successful search by valid payment reference**

- **Given** an authorized support employee is on the payment search interface and a payment exists with a unique reference,
- **When** the support employee enters that valid payment reference and submits the search,
- **Then** the system retrieves and displays the single matching payment record associated with that reference.

**Scenario 2: Full history display beyond status**

- **Given** a payment with a valid reference has progressed through multiple stages,
- **When** the support employee views the retrieved payment,
- **Then** the system displays the full available chronological history of recorded events and states associated with that payment rather than showing only its latest status.

**Scenario 3: Accurate payment lifecycle representation**

- **Given** a payment has recorded state transitions
- **When** the payment history is displayed,
- **Then** the history accurately reflects the valid recorded transitions (e.g., Initiated → FundsHeld → SentToBiller → Completed, or Initiated → Rejected) and never displays or implies invalid state transitions.

**Scenario 4: Display of recorded financial events**

- **Given** a payment has associated money movement records (such as initial fund holds, final wallet charges, hold releases, or refunds),
- **When** the support employee inspects the payment history,
- **Then** all recorded financial events linked to that payment are accurately presented alongside the payment's progression.

**Scenario 5: Display of Unknown payments and subsequent resolution**

- **Given** a payment experienced a biller timeout and transitioned from SentToBiller to Unknown
- **When** the support employee searches for the payment by reference,
- **Then** the history clearly shows the transition to Unknown (without an automatic premature refund) and displays any subsequently recorded resolution (Unknown → Completed or Unknown → Failed) if it occurred.

**Scenario 6: Display of Failed payments and hold release or refund details**

- **Given** a payment transitioned to Failed (either directly from SentToBiller or after Unknown),
- **When** the support employee views the payment's history,
- **Then** the history clearly reflects the Failed state and shows any recorded fund hold release or subsequent transition to Refunded (Failed → Refunded) when applicable.

**Scenario 7: No matching payment found**

- **Given** an authorized support employee submits a syntactically valid payment reference that does not match any existing payment in the system,
- **When** the system performs the search,
- **Then** the system displays a clear message indicating that no matching payment was found and does not expose data belonging to any other payment or customer.

**Scenario 8: Invalid or empty reference input**

- **Given** an authorized support employee submits an empty search field or an improperly formatted payment reference,
- **When** the system validates the search input,
- **Then** the system rejects the search request and displays a clear validation message prompting for a valid payment reference.

**Scenario 9: Strictly read-only access**

- **Given** a support employee searches for and views a payment's full history (including payments in intermediate states such as Unknown or Failed),
- **When** the payment details and history are retrieved and displayed,
- **Then** the system performs no state transitions creates no ledger entries alters no wallet balances, and provides no action through this view to modify, cancel, or refund the payment.

**Scenario 10: Access control for unauthorized users**

- **Given** a user is unauthenticated or lacks support employee authorization,
- **When** the user attempts to search for a payment or access a payment's history,
- **Then** the system denies access and does not disclose any payment or customer records.

### US #21: Manually Block and Unblock an Account

- **Story ID:** US #21
- **Priority:** Should
- **Actors:** Support Employee, System

**User Story**

> As a Support Employee, I would like to manually block and unblock an account, So that I can prevent suspected or restricted accounts from initiating new payments and restore their access when appropriate.

#### Acceptance Criteria

**Scenario 1: Successfully block an account**

- **Given** an authorized support employee has identified an existing unblocked account in PayLink,
- **When** the support employee submits a request to block the account,
- **Then** the system updates the account's blocking status to Blocked and confirms that the account is blocked.

**Scenario 2: Successfully unblock a manually blocked account**

- **Given** an authorized support employee has identified an existing account that is currently manually Blocked,
- **When** the support employee submits a request to unblock the account,
- **Then** the system updates the account's blocking status to Unblocked and confirms that the block has been removed.

**Scenario 3: Blocked account cannot initiate a new payment**

- **Given** an account has an active manual block applied by a support employee,
- **When** a payment initiation request is submitted for that account,
- **Then** the Fraud Checks module's blocked-account check intercepts the request before funds are held or the biller is called and transitions the payment from Initiated to Rejected with a clear rejection reason.

**Scenario 4: Unblocked account can proceed with payments subject to standard checks**

- **Given** an account's manual block has been removed by a support employee and no other block applies,
- **When** a new payment is initiated for that account,
- **Then** the payment passes the blocked-account check and proceeds through the remaining Fraud Checks chain (daily limits and velocity checks) and normal payment lifecycle

**Scenario 5: Attempting to block an already blocked account**

- **Given** an account is already in a Blocked state,
- **When** an authorized support employee submits a request to block the same account,
- **Then** the system handles the duplicate block request without corrupting the account status or wallet balance

**Scenario 6: Attempting to unblock an already unblocked account**

- **Given** an account is currently Unblocked (not blocked),
- **When** an authorized support employee submits a request to unblock the account,
- **Then** the system leaves the account in an unblocked state without modifying wallet balances or payment records

**Scenario 7: Attempting to block or unblock a non-existent account**

- **Given** an authorized support employee submits a block or unblock request for an account identifier that does not exist in PayLink,
- **When** the system validates the target account,
- **Then** the system rejects the request and displays a clear error message indicating that the account was not found.

**Scenario 8: Unauthorized access is denied**

- **Given** a user is unauthenticated or does not possess support employee permissions to manage account blocks,
- **When** the user attempts to block or unblock an account,
- **Then** the system denies the request and leaves the target account's status unchanged.

**Scenario 9: Existing payments in progress are not automatically altered**

- **Given** an account has one or more payments currently in progress (e.g., FundsHeld, SentToBiller, or Unknown)
- **When** a support employee blocks the account,
- **Then** the system does not automatically cancel, refund, or force an invalid lifecycle transition on those existing in-progress payments, and does not alter the wallet's balance.

**Scenario 10: Manual block does not expire automatically after 10 minutes**

- **Given** a support employee manually blocks an account,
- **When** 10 minutes elapse without an explicit unblock action by an authorized support employee,
- **Then** the account remains Blocked (it does not expire automatically like a velocity-based block).

**Scenario 11: Recording support employee block/unblock actions for auditability**

- **Given** an authorized support employee successfully blocks or unblocks an account,
- **When** the account's blocking status is updated,
- **Then** the system records the action details (such as the support employee identifier, target account, action performed, and timestamp).

### US #22: Customer SMS and Push Notifications on Payment Completion and Failure

- **Story ID:** US #22
- **Priority:** Must
- **Actors:** Customer, System (Payment Processing & Notifications modules), External SMS/Push Notification Providers

**User Story**

> As a Customer, I Want to receive both an SMS and a push notification when my payment completes or fails, So that I am promptly informed of my payment outcome and receipt status without impacting the reliability of my payment processing.

#### Acceptance Criteria

**Scenario 1: Successful payment completion triggers SMS and push notification**

- **Given** a customer's payment has been confirmed by the biller and transitions to the Completed state
- **When** the Payment Processing module notifies the Notifications module of the payment completion,
- **Then** the Notifications module formats the completion receipt using its message templates and sends both an SMS and a push notification to the customer.

**Scenario 2: Payment failure triggers SMS and push notification**

- **Given** a customer's payment is refused by the biller and transitions to the Failed state with the fund hold released
- **When** the Payment Processing module notifies the Notifications module of the payment failure,
- **Then** the Notifications module formats the failure message using its message templates (including the failure reason) and sends both an SMS and a push notification to the customer.

**Scenario 3: SMS provider outage does not prevent payment completion**

- **Given** a biller confirms a payment as successful while the external SMS provider is unavailable or failing
- **When** the system finalizes the payment and attempts to dispatch the completion notifications,
- **Then** the payment still transitions to and remains in the Completed state, and the SMS delivery failure does not block or reverse payment completion.

**Scenario 4: SMS Retry and Recovery After Delivery Failure**

- **Given** an SMS notification triggered by payment completion or failure fails on its initial delivery attempt,
- **When** the Notifications module executes its retry policy,
- **Then** the system retries sending the failed SMS 3 times, and if all retries fail, marks the SMS notification as Undelivered without affecting the payment record.
- **And** the system must retain the undelivered notification and associate it with its corresponding payment reference.
- **And** the undelivered notification must be added to a retry queue for future delivery attempts.
- **And** the system must schedule queued notifications for delivery at different times to avoid sending all pending messages simultaneously.
- **And** once the SMS is successfully delivered, the notification delivery status must be updated accordingly.
- **And** the system must not create duplicate payment transactions or modify the original payment status during notification retries.

**Scenario 5: Unknown payment does not trigger completion or failure notifications**

- **Given** a biller request times out and the payment transitions from SentToBiller to Unknown
- **When** the payment enters the Unknown state,
- **Then** the system does not send a payment completion notification or a payment failure notification (and instead informs the customer that the payment is still being processed).

**Scenario 6: Resolution of an Unknown payment triggers the corresponding outcome notifications**

- **Given** a payment was previously in the Unknown state and subsequently receives a confirmed resolution transitioning it to either Completed (Unknown → Completed) or Failed (Unknown → Failed)
- **When** the confirmed transition to Completed or Failed occurs,
- **Then** the Notifications module dispatches the corresponding completion or failure SMS and push notification to the customer

**Scenario 7: Notification delivery failures do not alter payment state or wallet balances**

- **Given** a payment has reached Completed or Failed and either the SMS provider, push notification provider, or both fail to deliver the message,
- **When** the notification delivery fails or exhausts retries,
- **Then** the payment's lifecycle state remains unchanged, no duplicate wallet debit or unintended refund is triggered, and the customer's wallet balance and ledger entries remain intact.

**Scenario 8: Duplicate payment events do not cause duplicate completion or failure notifications**

- **Given** a payment has already transitioned to Completed or Failed (or receives a duplicate asynchronous biller callback that is ignored),
- **When** the duplicate callback or redundant event is received by the system,
- **Then** the system ignores the duplicate transition and does not re-trigger duplicate completion or failure SMS and push notifications.

### US #23: Failed Notification Retry and Undelivered Status Handling

- **Story ID:** US #23
- **Priority:** Should
- **Actors:** System (Notifications Module), External Notification Providers (SMS and Email Providers)

**User Story**

> As a PayLink System, I Want to retry failed SMS and email notifications 3 times and mark them as undelivered if all retries fail, So that transient notification delivery failures can recover without blocking, delaying, or altering payment processing.

#### Acceptance Criteria

**Scenario 1: Failed SMS delivery triggers the 3-retry process**

- **Given** an SMS notification has been triggered and its initial delivery attempt to the SMS provider fails
- **When** the Notifications module handles the delivery failure,
- **Then** the system initiates the retry process to re-attempt sending the SMS up to 3 times.

**Scenario 2: Failed email delivery triggers the 3-retry**

- **Given** an email notification has been triggered and its initial delivery attempt to the email provider fails
- **When** the Notifications module handles the delivery failure,
- **Then** the system initiates the retry process to re-attempt sending the email up to 3 times.

**Scenario 3: Notification is marked undelivered after 3 retries are exhausted**

- **Given** an SMS or email notification has failed its initial delivery attempt and continues to fail across all 3 subsequent retry attempts
- **When** the 3rd retry attempt fails,
- **Then** the Notifications module stops retrying and marks the notification status as undelivered

**Scenario 4: Notification succeeding during a retry attempt is marked delivered without further retries**

- **Given** an SMS or email notification failed its initial delivery attempt and is undergoing retries,
- **When** one of the retry attempts (1st, 2nd, or 3rd retry) succeeds with the notification provider,
- **Then** the system records the notification as delivered and does not execute any remaining retry attempts for that notification.

**Scenario 5: SMS provider outage does not prevent payment completion**

- **Given** a biller confirms a payment as successful while the SMS provider is unavailable or experiencing an outage
- **When** the payment completes and the resulting SMS delivery fails and enters the retry process,
- **Then** the payment transitions to and remains in the Completed state regardless of the ongoing SMS retries or eventual undelivered status.

**Scenario 6: Notification retry failures do not alter payment lifecycle state or wallet balances**

- **Given** a notification associated with a payment fails repeatedly across all 3 retries and is marked undelivered,
- **When** the notification reaches the undelivered state,
- **Then** the associated payment's lifecycle state remains unchanged, no duplicate charge or unintended refund is triggered, and wallet balances and ledger entries remain unaffected.

**Scenario 7: Independent tracking of separate notifications**

- **Given** multiple notifications exist in the system (such as notifications for different payments, or separate SMS and email notifications),
- **When** one notification fails and enters the 3-retry cycle or is marked undelivered,
- **Then** the retry count and delivery status are tracked independently per notification without cancelling, delaying, or marking other notifications as undelivered.

**Scenario 8: Separation of notification delivery status from payment status**

- **Given** a payment has reached a confirmed outcome (Completed or Failed) and its notification is either retrying or marked undelivered,
- **When** the system records or reports the notification state,
- **Then** the notification delivery status (e.g., retrying, delivered, undelivered) is maintained separately from the payment's lifecycle status.

### US #24: Dynamic Configuration of Fee and Payment Limit Values

- **Story ID:** US #24
- **Priority:** Should
- **Actors:** Admin, System (Fees and Commissions, Fraud Checks, and Audit Logging modules)

**User Story**

> As an AdminSystem, I Want to edit fee and payment limit configuration values without redeploying the system, So that PayLink can update service fees, promotional parameters, and transaction limits dynamically while keeping business rules separated from application code.

#### Acceptance Criteria

**Scenario 1: Admin edits a supported fee configuration value**

- **Given** the system holds thefee parameters in configuration (such as the fixed electricity/water fee of 2.50 EGP, mobile top-up percentage of 1.5% and 1 EGP minimum, or internet tiered fees of 2 EGP and 4 EGP),
- **When** an authorized admin updates a supported fee configuration value using exact decimal monetary representation,
- **Then** the system stores the new fee configuration value without requiring code changes or system redeployment.

**Scenario 2: Admin edits a supported payment limit configuration value**

- **Given** the system holds the payment limit parameters in configuration (minimum single payment of 5 EGP, maximum single payment of 10,000 EGP, basic daily limit of 5,000 EGP, and verified daily limit of 30,000 EGP),
- **When** an authorized admin updates a supported payment limit configuration value using exact decimal monetary representation,
- **Then** the system stores the new limit configuration value without requiring code changes or system redeployment.

**Scenario 3: Updated fee and limit values are applied by business logic**

- **Given** an admin has updated a fee value or a payment limit value in configuration,
- **When** a customer initiates a new payment following the configuration update,
- **Then** the Fees and Commissions module calculates the fee using the updated fee value and the Fraud Checks module validates the payment against the updated limit value

**Scenario 4: System preserves all fee calculation structures**

- **Given** an admin updates parameter values for fixed fees, percentage fees with a minimum threshold, tiered fees, or promotional fees,
- **When** the Fees and Commissions module computes fees for payments across those categories,
- **Then** the module continues executing the respective fee structure (fixed amount, percentage subject to minimum fee, amount-based tiering, or zero-fee promotion) with the updated parameter values and exact decimal arithmetic.

**Scenario 5: System preserves the relationship between daily limits and verification levels**

- **Given** the system enforces separate daily payment limits for Basic accounts (default 5,000 EGP) and Verified accounts (default 30,000 EGP),
- **When** an admin updates the daily payment limit configured for Basic accounts or Verified accounts,
- **Then** the updated limit applies strictly to its corresponding verification level without altering customers' verification levels or conflating Basic and Verified account limits.

**Scenario 6: Admin edits promotion configuration without altering the underlying promotion rule**

- **Given** the promotion rule where the service fee becomes 0 EGP for one chosen biller during a configurable promotion period with start and end dates,
- **When** an admin updates the configured promotional biller, start date, or end date,
- **Then** the system applies the 0 EGP fee strictly to the newly configured biller within the updated start and end dates while preserving the underlying promotion evaluation rule

**Scenario 7: Invalid configuration updates are handled safely without corrupting active settings**

- **Given** an admin attempts to submit a configuration update with a malformed or non-numeric monetary value (or a value violating basic type/decimal integrity),
- **When** the system processes the update request,
- **Then** the system rejects the invalid update, preserves the previously active valid configuration values, and does not corrupt ongoing fee or limit evaluations

**Scenario 8: Administrative configuration changes are written to the audit log**

- **Given** an authorized admin modifies a fee or payment limit configuration value,
- **When** the configuration update succeeds,
- **Then** the system writes an entry for the admin action to the audit log in accordance with US #25 and NFR-05.

**Scenario 9: Supported configuration updates require no redeployment**

- **Given** PayLink is running with externalized configuration for fees and limits,
- **When** an admin updates any supported fee or limit parameter,
- **Then** the change is applied through configuration rather than modifying source code, rebuilding, or redeploying the application.

**Scenario 10: Historical payments remain unaffected by subsequent configuration updates**

- **Given** payments have already been completed prior to a configuration update with historical fees and limits recorded,
- **When** an admin updates fee or limit configuration values,
- **Then** previously completed payments, recorded fees, and ledger entries remain unaltered

### US #25: Audit Logging of Money Movements and Admin Actions

- **Story ID:** US #25
- **Priority:** Must
- **Actors:** System, Admin, Support Employee, Customer, Agent

**User Story**

> As a PayLink System, I Want to write every money movement and administrative action to an immutable audit log capturing who performed the action, when it occurred, and why it occurred, So that PayLink maintains complete financial and operational accountability without duplicating ledger responsibilities.

#### Acceptance Criteria

**Scenario 1: Wallet top-up money movement is written to the audit log**

- **Given** a customer tops up their wallet via simulated card (TopUpNet) or agent cash
- **When** the top-up succeeds and creates a CREDIT ledger entry
- **Then** the system writes an audit log entry recording who initiated the top-up, when it occurred, why it occurred (wallet top-up), and the affected wallet/top-up reference.

**Scenario 2: Payment hold, completed charge, and hold release are written to the audit log**

- **Given** a customer (or an agent on behalf of a customer) initiates a bill payment
- **When** funds are held before calling the biller charged upon completion, or released upon payment failure,
- **Then** the system writes a corresponding audit log entry for each money movement alongside its ledger entry, identifying the actor (who), timestamp (when), and lifecycle reason (why).

**Scenario 3: Agent commission credit is written to the audit log**

- **Given** an agent-initiated bill payment reaches Completed and 40% of the service fee is credited to the agent's wallet
- **When** the commission CREDIT ledger entry is created,
- **Then** the system writes an audit log entry recording the commission credit, timestamp, reason (agent commission on completed payment), and target agent wallet.

**Scenario 4: Approved refund money movement is written to the audit log**

- **Given** a support employee approves a customer's refund request for a completed payment
- **When** the refunded amount is credited back to the customer's wallet,
- **Then** the system writes an audit log entry capturing the refund money movement, who approved/triggered it, when it occurred, and why it occurred.

**Scenario 5: Admin biller and service changes are written to the audit log**

- **Given** an authorized admin adds, edits, or disables a biller or service
- **When** the change is saved,
- **Then** the system writes an audit log entry identifying the admin (who), timestamp (when), action details, and reason (why), without creating a financial ledger entry.

**Scenario 6: Admin fee and limit configuration updates are written to the audit log**

- **Given** an authorized admin edits a fee or payment limit configuration value without redeploying
- **When** the updated configuration is saved,
- **Then** the system writes an audit log entry recording the admin (who), timestamp (when), affected parameter, and reason (why), without creating a financial ledger entry.

**Scenario 7: Support account block and unblock actions are recorded**

- **Given** an authorized support employee manually blocks or unblocks an account
- **When** the account's blocking status is updated,
- **Then** the system records an audit log entry identifying the support employee (who), timestamp (when), target account, and reason (why)

**Scenario 8: Duplicate TopUpNet callback is ignored and logged without duplicate credit**

- **Given** a wallet top-up via TopUpNet has already completed for a unique reference
- **When** TopUpNet sends the exact same successful callback a second time,
- **Then** the system ignores the duplicate callback, so no second ledger entry or wallet credit occurs and writes an audit log entry recording that the duplicate callback was ignored, when it arrived, and why.

**Scenario 9: Separation between Ledger and Audit Log responsibilities**

- **Given** any money movement or administrative action occurs in PayLink,
- **When** the system records the event,
- **Then** wallet available and held balances are computed strictly from LedgerEntry records while the audit log stores accountability metadata (who, when, why) without overwriting wallet balances or duplicating ledger calculations.

### US #26: Daily Settlement File Reconciliation and Discrepancy Reporting

- **Story ID:** US #26
- **Priority:** Should
- **Actors:** System (Reconciliation & Payment Processing modules), External Billers (ElectroCo, AquaCo, TopUpNet, NetCo), Support Employee / Admin (report consumers)

**User Story**

> As a PayLink System, I Want to compare PayLink's internal payment records against each biller's daily settlement file during nightly reconciliation and produce a daily reconciliation report, So that uncertain (Unknown) payments can be accurately resolved and any discrepancies between PayLink and the biller are flagged for investigation.

#### Acceptance Criteria

**Scenario 1: Matching completed payments between PayLink and the settlement file**

- **Given** PayLink has payments in the Completed state for a biller and the biller's daily settlement file contains matching payment references and amounts,
- **When** the nightly reconciliation process runs,
- **Then** the system matches those payment records against the settlement entries and includes them as reconciled matches in the daily reconciliation report.

**Scenario 2: Resolving an Unknown payment found in the settlement file to Completed**

- **Given** a payment in PayLink is in the Unknown state (due to an earlier biller timeout) and its unique reference appears in the biller's settlement file,
- **When** the nightly reconciliation process compares PayLink records with the settlement file,
- **Then** the payment transitions from Unknown to Completed in accordance with US #11 and finalizes the wallet settlement.

**Scenario 3: Resolving an Unknown payment missing from the settlement file to Failed**

- **Given** a payment in PayLink is in the Unknown state and no matching payment is found in the biller's daily settlement file,
- **When** the nightly reconciliation process confirms the absence of the payment in the settlement file,
- **Then** the payment transitions from Unknown to Failed in accordance with US #11 and releases the held funds without having refunded it prematurely.

**Scenario 4: Flagging a Failed PayLink payment that appears in the settlement file**

- **Given** a payment is recorded as Failed in PayLink, yet a matching payment entry appears in the biller's settlement file,
- **When** the nightly reconciliation process detects this conflict,
- **Then** the system does not perform an invalid transition from Failed to Complete and instead flags the payment as a discrepancy in the daily reconciliation report for a support employee to review

**Scenario 5: Flagging missing or unmatched settlement discrepancies**

- **Given** a payment is marked Completed in PayLink but is missing from the biller's settlement file, or an entry in the settlement file has no matching PayLink payment or has a mismatched amount,
- **When** the nightly reconciliation process compares both sources,
- **Then** the system records each mismatch as a discrepancy in the daily reconciliation report with clear details for investigation.

**Scenario 6: Supporting biller-specific settlement file formats**

- **Given** PayLink integrates with multiple billers using different formats (including ElectroCo, AquaCo, TopUpNet, and NetCo's daily batch CSV),
- **When** a biller's daily settlement file is processed for reconciliation,
- **Then** the system parses the biller's settlement records and executes the daily reconciliation comparison consistently across supported billers.

**Scenario 7: Producing the daily reconciliation report separate from financial totals**

- **Given** the nightly reconciliation comparison for a settlement file finish,
- **When** the system generates the output report,
- **Then** it produces a daily reconciliation discrepancy report rather than replacing or merging it with the admin daily financial totals report

### US #27: Customer Refund Request and Support Approval for Completed Payments

- **Story ID:** US #27
- **Priority:** Could
- **Actors:** Customer, Support Employee, System (Accounts and Wallet, Payment Processing, and Audit Logging modules)

**User Story**

> As a Customer, I Want to request a refund for a completed payment and have a support employee review and approve it, So that funds from eligible completed payments can be returned to my wallet through a controlled review process.

#### Acceptance Criteria

**Scenario 1: Customer successfully submits a refund request for a completed payment**

- **Given** an authenticated customer owns a payment whose current lifecycle state is Completed,
- **When** the customer submits a refund request for that payment,
- **Then** the system records the refund request for support review without immediately crediting the customer's wallet or creating a ledger entry.

**Scenario 2: System rejects a refund request for a payment that is not Completed**

- **Given** a payment is in any state other than Completed (such as Initiated, FundsHeld, SentToBiller, Unknown, Failed, Rejected, or Refunded),
- **When** the customer attempts to submit a refund request for that payment
- **Then** the system rejects the refund request with a clear reason indicating that only Completed payments are eligible.

**Scenario 3: Customer cannot request a refund for another customer's payment**

- **Given** a Completed payment belongs to Customer A,
- **When** Customer B attempts to submit a refund request for that payment,
- **Then** the system denies the request and does not create a refund request.

**Scenario 4: Support employee approves a pending refund request and wallet is credited**

- **Given** a customer's refund request for a Completed payment is pending review,
- **When** an authorized support employee approves the refund request,
- **Then** the Accounts and Wallet module credits the customer's wallet, creates a corresponding CREDIT ledger entry and writes the refund money movement (and support approval) to the audit log

**Scenario 5: Support employee rejects/declines a pending refund request**

- **Given** a customer's refund request for a Completed payment is pending review,
- **When** an authorized support employee declines the refund request,
- **Then** the request is marked as declined/rejected, no funds are credited to the customer's wallet, no ledger entry is created, and the payment remains Completed.

**Scenario 6: Prevention of duplicate refund requests or duplicate payouts on the same payment**

- **Given** a Completed payment already has an active pending refund request or has already been refunded,
- **When** the customer submits another refund request (or a support employee attempts to approve an already processed refund),
- **Then** the system prevents duplicate refund creation or double crediting the customer's wallet.

**Scenario 7: Handling of the payment lifecycle state transition upon refunding a Completed payment**

- **Given** US #11 defines Completed as a final state with Failed → Refunded as the only defined refund transition, while US #27 permits refunding a Completed payment,
- **When** a support-approved refund for a Completed payment is processed,
- **Then** the system records the refund outcome consistently without introducing an unauthorized or silent state-machine violation

### US #28: Admin Daily Financial and Failure Totals Report

- **Story ID:** US #28
- **Priority:** Could
- **Actors:** Admin, System (Payment Processing, Fees and Commissions, and Accounts and Wallet modules)

**User Story**

> As an admin, I Want to view daily totals for payments, service fees earned, agent commissions paid, and payment failures per biller, So that I can monitor PayLink's daily transaction activity, revenue, commission payouts, and biller failure rates accurately.

#### Acceptance Criteria

**Scenario 1: Admin views daily payment totals for a selected date**

- **Given** an authorized admin selects a specific date that has recorded payments in PayLink,
- **When** the admin requests the daily totals report for that date,
- **Then** the system calculates and displays the daily payment totals corresponding strictly to that selected date using exact decimal representation.

**Scenario 2: Admin views total service fees earned for a selected date**

- **Given** payments completed on the selected date had service fees calculated according to the configured fixed, percentage, tiered, and promotional rules
- **When** the admin views the daily totals for that date,
- **Then** the system displays the exact decimal sum of service fees earned for that date (including 0.00 EGP for transactions covered by an active promotion period).

**Scenario 3: Admin views total agent commissions paid for a selected date**

- **Given** agent-initiated payments completed on the selected date earned commissions calculated as 40% of the service fee and credited to the agents' wallets upon completion
- **When** the admin views the daily totals for that date,
- **Then** the system displays the exact decimal total of agent commissions paid for that date, excluding any non-agent payments or incomplete payments.

**Scenario 4: Admin views payment failures grouped per biller for a selected date**

- **Given** multiple billers (such as ElectroCo, AquaCo, TopUpNet, and NetCo) processed payments on the selected date and some payments transitioned to Failed
- **When** the admin views the daily totals for that date,
- **Then** the system displays the count of payment failures grouped individually by each biller for that selected date.

**Scenario 5: Displayed figures correspond strictly to the selected day**

- **Given** payment activity exists across multiple calendar days,
- **When** the admin selects a specific target date to view daily totals,
- **Then** the system includes only transactions belonging to that selected day and excludes activity from earlier or later days.

**Scenario 6: Handling a selected date with zero recorded activity**

- **Given** an authorized admin selects a valid date on which no payments, fees, commissions, or failures occurred,
- **When** the admin requests the daily totals for that date,
- **Then** the system displays zero totals (0 / 0.00 EGP) without failing or pulling figures from another date.

**Scenario 7: Read-only viewing with no impact on financial records**

- **Given** an admin views the daily totals report for any date,
- **When** the figures are aggregated and displayed,
- **Then** no ledger entries wallet balances, or payment lifecycle states are created or modified.

## 4. Non-Functional Requirements

1. **NFR-01: Correctness - Zero double charges and zero negative balances in the concurrency and duplicate tests**

   | Attribute | Specification |
      |---|---|
   | NFR ID | NFR-01 |
   | Name | Correctness |
   | Description | The system shall maintain strict financial integrity across all bill payments by enforcing exact decimal arithmetic, append-only ledger accounting, explicit distinction between held and settled funds, idempotent request handling, and atomic concurrency control |
   | Measurement Metric | Count of double charges (duplicate ledger debits for a single logical payment) and count of negative wallet available balances observed across automated test runs |
   | Target Value | 0 double charges and 0 negative balances in the concurrency and duplicate tests |
   | Verification Method | Automated concurrency and duplicate-request integration tests validating wallet balances, ledger entries, and payment states |
   | Priority | Must |

   **Acceptance Criteria**

   **Scenario 1: Duplicate Payment Request (Idempotency)**

    - **Given** a customer wallet has an available balance sufficient for a bill payment (e.g., 100.00) and a held balance of 0.00,
    - **When** the mobile application sends two identical payment requests for 60.00 carrying the same idempotency key (either sequentially or concurrently),
    - **Then** the system processes the payment lifecycle once (placing 60.00 on hold prior to contacting the biller, and either settling the final charge upon success, releasing the hold upon definitive failure, or retaining the hold if status is Unknown),
    - **And** the second request returns the exact original payment result without creating a second hold or final charge,
    - **And** the ledger reflects at most one financial transaction for that payment, leaving the available balance at 40.00 (if succeeded or Unknown) or 100.00 (if definitively failed).

   **Scenario 2: Two Simultaneous Payments Exceeding Available Balance (Concurrency)**

    - **Given** a customer wallet has an available balance of 100.00 and a held balance of 0.00,
    - **When** two distinct payment requests for 60.00 each (with different idempotency keys) arrive simultaneously from that wallet,
    - **Then** the system atomically evaluates available funds so that exactly one request places 60.00 on hold and proceeds to the biller,
    - **And** the competing request is immediately rejected due to insufficient available funds without creating a hold or contacting the biller,
    - **And** the wallet's derived available balance never drops below 0.00 at any point during or after execution.

2. **NFR-02: Performance - 100 payments per second sustained for 1 minute against the mock billers**

   | Attribute | Specification |
      |---|---|
   | NFR ID | NFR-02 |
   | Name | Performance |
   | Description | The system shall sustain a continuous throughput of 100 bill-payment transactions per second for 1 uninterrupted minute while integrating with the configured mock billers |
   | Measurement Metric | Sustained payment throughput (payments per second) measured over a 60- second continuous load window. |
   | Target Value | 100 payments per second sustained for 1 minute (6,000 total payments) against the mock billers. |
   | Verification Method | Automated constant-rate load test executing against the live mock biller endpoints over a 60-second test window. |
   | Priority | Must |

   **Acceptance Criteria**

   **Scenario 1: Sustained Live Payment Throughput**

    - **Given** the live mock billers (ElectroCo, AquaCo, and TopUpNet) are running and reachable, and test customer wallets hold sufficient available balances to cover all test payments,
    - **When** an automated load generator submits a continuous stream of 100 valid bill-payment requests per second for 60 consecutive seconds (6,000 total requests),
    - **Then** PayLink sustains an average processing throughput of at least 100 payments per second across the 60-second window without rejecting requests due to system overload,
    - **And** every request is deterministically accepted, processed against its respective mock biller within the 10-second live timeout, and logged with its timestamp and resulting status (Success, Failed, Accepted/Pending Callback, or Unknown).

   **Throughput and Payment Lifecycle Definitions in PayLink:** In PayLink, throughput measures the rate at which the backend handles bill-payment requests per second without stalling or dropping traffic. Because mock billers behave differently, "payments per second" must be distinguished across four stages:

    - **Received:** The payment request arrives at the PayLink API.
    - **Accepted:** PayLink validates the request, places funds on hold, and admits the payment for processing.
    - **Processed:** PayLink completes its live interaction with the mock biller within the 10-second timeout—receiving an immediate confirmation (ElectroCo), a 2–4 second XML confirmation (AquaCo), or an initial "accepted" acknowledgment (TopUpNet).
    - **Completed:** The payment reaches its final terminal state (Success or Failed). While ElectroCo and AquaCo complete during initial processing, TopUpNet completes minutes later upon receiving an asynchronous callback.

3. **NFR-03: Resilience - A biller outage does not stop payments to otherbillers**

   | Attribute | Specification |
      |---|---|
   | NFR ID | NFR-03 |
   | Name | Resilience |
   | Description | The system shall isolate faults within individual biller integrations so that an outage, timeout, or error in one biller does not block or interrupt payment processing for other available billers. |
   | Measurement Metric | Continuity of payment processing for healthy billers (and adherence to payment lifecycle rules for the affected biller) during a simulated single-biller outage. |
   | Target Value | A biller outage does not stop payments to other billers. |
   | Verification Method | Automated fault-injection integration test simulating an outage on one mock biller while sending concurrent payment requests to all active billers. |
   | Priority | Must |

   **Acceptance Criteria**

   **Scenario 1: Single Live Biller Outage Does Not Block Healthy Billers**

    - **Given** all live mock billers (ElectroCo, AquaCo, and TopUpNet) are initially operational, and test customer wallets hold sufficient available balances,
    - **When** one live mock biller (for example, AquaCo) becomes unavailable (unresponsive or returning errors) while customers concurrently submit payment requests to both the unavailable biller and the remaining healthy billers (ElectroCo and TopUpNet),
    - **Then** PayLink continues processing payments to the healthy billers according to their normal behavior (immediate confirmation for ElectroCo and "accepted" acknowledgment for TopUpNet) without blocking or failing them,
    - **And** requests sent to the unavailable biller follow the defined payment lifecycle transitioning to Failed (withheld funds released) if definitively rejected before reaching the biller or transitioning to Unknown after the 10-second timeout (withheld funds retained and not automatically refunded).

   **What Resilience Means in PayLink:** In PayLink, resilience is fault isolation across the Biller Integration module's per-biller adapters. Because each biller (ElectroCo, AquaCo, TopUpNet, and optional NetCo) uses a distinct protocol and exhibits different response behavior, a failure or hang in one adapter must remain contained. Unhealthy biller traffic must resolve cleanly via error handling or the 10-second live timeout (Unknown status with funds kept on hold), while healthy billers continue accepting and processing customer payments uninterrupted.

4. **NFR-04: Modifiability - Adding a biller touches only the Biller Integration module and configuration**

   | Attribute | Specification |
      |---|---|
   | NFR ID | NFR-04 |
   | Name | Modifiability |
   | Description | The system shall encapsulate external biller communication protocols, payload structures, unit conversions, and security signing inside dedicated per-biller adapters within the Biller Integration module, allowing new billers to be added or existing biller APIs to be updated without modifying core business modules. |
   | Measurement Metric | Set of system modules and source files modified when adding a new biller or updating an existing biller's external API version. |
   | Target Value | Adding a biller touches only the Biller Integration module and configuration. |
   | Verification Method | Architectural code-change inspection (repository diff audit) and integration regression testing performed when onboarding a new mock biller and upgrading an existing biller adapter. |
   | Priority | Must |

   **Acceptance Criteria**

   **Scenario 1: Adding a New Biller**

    - **Given** PayLink is operational with existing billers (ElectroCo, AquaCo, TopUpNet, and optional NetCo),
    - **When** a developer integrates a new external biller by adding its adapter to the Biller Integration module and updating system configuration,
    - **Then** zero files inside Payment Processing, Accounts and Wallet, Biller Catalog, Fees and Commissions, or Notifications are modified,
    - **And** existing billers continue processing inquiries and payments normally without regression,
    - **And** customers can discover and pay bills for the newly added biller end-to-end.

   **Scenario 2: ElectroCo API Version 2 Change**

    - **Given** PayLink integrates with ElectroCo using its existing adapter,
    - **When** ElectroCo updates to API Version 2 renaming request/response fields, changing amounts from Egyptian pounds to piasters, and requiring a digital signature on every request and the team updates the ElectroCo integration,
    - **Then** code changes are confined strictly to the ElectroCo adapter (and its configuration, if applicable),
    - **And** Payment Processing, Accounts and Wallet, Biller Catalog, Fees and Commissions, Notifications, and other biller adapters remain completely unchanged,
    - **And** ElectroCo bill inquiries and payments succeed under the new API contract while wallet balances continue to be tracked accurately in Egyptian pounds.

   **What Modifiability Means in PayLink:** In PayLink, modifiability means isolating all external biller specifics behind a uniform internal Biller Integration interface. Core modules Payment Processing, Accounts and Wallet, Biller Catalog, Fees and Commissions, and Notifications operate solely on PayLink's internal domain concepts (such as standard monetary amounts in Egyptian pounds and generic payment states). Consequently, onboarding a new biller requires only adding a new adapter and configuration entry, while external API breaking changes (such as ElectroCo's API v2 update) are absorbed entirely within that single biller's adapter.

5. **NFR-05: Auditability - 100% of money movements have an audit record with who, when and why**

   | Attribute | Specification |
      |---|---|
   | NFR ID | NFR-05 |
   | Name | Auditability |
   | Description | The system shall record a complete, verifiable audit entry containing who initiated the action, when it occurred, and why it happened for every financial money movement across all wallet and bill-payment operations. |
   | Measurement Metric | Audit coverage percentage: (Number of money movements with complete audit records / Total number of money movements) × 100, where a complete audit record contains Who, When, and Why. |
   | Target Value | 100% (100% of money movements have an audit record with who, when and why). |
   | Verification Method | Automated end-to-end integration test suite exercising all financial operations and auditing 1:1 linkage and field completeness between ledger movements and audit records. |
   | Priority | Must |

   **Acceptance Criteria**

   **Scenario 1: Wallet Top-up**

    - **Given** a registered customer initiates a wallet top-up using a simulated card payment or agent cash
    - **When** the top-up succeeds and creates a ledger entry increasing the customer's available balance (FR-5),
    - **Then** a corresponding audit record is written to the audit log (FR-25) capturing Who initiated the top-up (the customer or agent), When the movement occurred, and why it occurred (e.g., wallet top-up via card/agent cash).

   **Scenario 2: Bill Payment (Hold, Final Charge, and Service Fee Income)**

    - **Given** a customer initiates a bill payment from a wallet with sufficient available balance
    - **When** PayLink moves the total amount from available to held balance prior to contacting the biller and the biller subsequently confirms the payment converting the hold into a final charge and recording service fee income,
    - **Then** each resulting money movement (Funds Hold, Final Charge, and Service Fee Income) has a corresponding audit record identifying Who triggered each step, When each occurred, and why each movement took place.

   **Scenario 3: Failed Payment (Hold Release)**

    - **Given** a bill payment has placed funds on hold in the customer's wallet ,
    - **When** the biller definitively rejects or fails the payment and PayLink releases the held funds back to the customer's available balance,
    - **Then** the Hold Release money movement has a corresponding audit record documenting Who triggered the release, when it occurred, and Why the hold was released (definitive payment failure).

   **Scenario 4: Agent Commission**

    - **Given** an agent submits a bill payment on behalf of a customer
    - **When** the payment completes and PayLink credits 40% of the service fee to the agent's wallet,
    - **Then** the Agent Commission money movement has a corresponding audit record specifying Who earned/triggered the credit, when it was credited, and why it occurred (commission for completed agent-assisted payment).

   **Scenario 5: Refund**

    - **Given** a customer requests a refund for an eligible completed payment and support approves the request (FR-27),
    - **When** PayLink returns the refunded amount to the customer's available wallet balance,
    - **Then** the Refund money movement has a corresponding audit record detailing Who approved/executed the refund, When it occurred, and Why the money was returned.

   **What Auditability Means in PayLink:** In PayLink, auditability establishes an unambiguous accountability trail for every financial operation—covering all seven money movements: Wallet Top-up, Funds Hold, Final Charge, Hold Release, Refund, Service Fee Income, and Agent Commission (40% of the service fee). Audit records are distinct from ledger entries: ledger entries serve financial accounting by recording immutable balance changes used to compute available and held balances, whereas audit records explain operational accountability (Who performed or triggered the movement, When it happened, and Why it occurred).

   **Metric Calculation:**

   Audit Coverage (%) = (Number of money movements with complete audit records / Total number of money movements) × 100

   A money movement counts toward the numerator only if it has a matching audit record containing non-empty, verifiable values for Who, When, and Why.

6. **NFR-06: Testability - At least 70%-line coverage on domain logic,measured in CI**

   | Attribute | Specification |
      |---|---|
   | NFR ID | NFR-06 |
   | Name | Testability |
   | Description | The system shall structure its core business rules independently from external dependencies so they can be verified through automated unit tests, achieving at least 70% line coverage on domain logic within the continuous integration (CI) pipeline. |
   | Measurement Metric | Domain logic line coverage percentage: (Number of executed executable lines in domain logic / Total number of executable lines in domain logic) × 100 |
   | Target Value | At least 70% line coverage on domain logic, measured in CI. |
   | Verification Method | Automated unit test execution and line-coverage report generation inside the GitHub Actions CI pipeline on repository pushes. |
   | Priority | Must |

   **Acceptance Criteria**

   **Scenario 1: Domain Logic Line Coverage Threshold Met in CI**

    - **Given** PayLink's domain logic modules (such as wallet balance calculations, payment lifecycle rules, idempotency, fees, commissions, limits, and refunds) are covered by automated unit tests,
    - **When** code changes are pushed to the repository and the GitHub Actions CI pipeline executes the build, lint, test, and coverage stages,
    - **Then** the CI pipeline generates a test coverage report scoped to the designated domain logic,
    - **And** the reported line coverage for domain logic is at least 70%.

   **Scenario 2: Domain Logic Line Coverage Falls Below Threshold**

    - **Given** automated unit tests are executed during a GitHub Actions CI pipeline run,
    - **When** the generated coverage report shows that executable line coverage for domain logic is below 70%,
    - **Then** the testability target is not met and the CI check flags the build as non-compliant with NFR-06 until sufficient unit tests are added.

   **What Testability and Line Coverage Mean in PayLink:**

    - **Testability in PayLink:** PayLink's core business rules must be isolated so they can be tested rapidly in memory without requiring live external billers, network calls, or a user interface.
    - **Domain Logic vs. Other Layers:**
        - **Domain Logic (In Scope):** Core business rules and calculations across PayLink's modules specifically ledger-based wallet balance calculations, payment state transitions, idempotency checks, fee calculations (fixed, percentage, tiered, promotional), 40% agent commission calculations, refund eligibility rules, fraud limit/velocity checks, and reconciliation discrepancy logic.
        - **Non-Domain Code (Excluded from this metric):** Infrastructure and framework wiring (database connection setup, HTTP routing/controllers, application startup), external integration adapters (REST/SOAP/CSV protocol formatting and network clients in Biller Integration and Notifications), and any UI code.
    - **Line Coverage Definition:** Line coverage measures the percentage of executable source code lines within the designated domain logic files that are executed during automated test runs. It is strictly distinct from branch coverage (which measures decision paths) and test pass rate (the percentage of test cases that pass).

## 5. Prioritization Summary

| Requirement ID | Short Name | Priority |
|---|---|---|
| US #1 | Registration | Must |
| US #2 | Customer Verification Upgrade | Should |
| US #3 | Wallet Balance and Transaction History | Must |
| US #4 | Wallet Top-Up | Must |
| US #5 | Wallet Ledger Management | Must |
| US #6 | Manage Billers and Services | Must |
| US #7 | View Billers and Required Fields | Must |
| US #8 | Bill Inquiry | Must |
| US #9 | Pay Bill from Wallet | Must |
| US #10 | Idempotent Payment Requests | Must |
| US #11 | Payment Lifecycle Management | Must |
| US #12 | Hold and Release Payment Funds | Must |
| US #13 | Payment Timeout and Status Re-Query | Must |
| US #14 | Asynchronous TopUpNet Callback Handling and Duplicate Prevention | Must |
| US #15 | Support Multiple Billers With Different Integration Formats | Must |
| US #16 | Fee Calculation and Promotion | Must |
| US #17 | Agent Payment and Commission | Should |
| US #18 | Payment Limit Validation | Must |
| US #19 | Velocity-Based Account Blocking | Should |
| US #20 | Search Payment and View Full History | Must |
| US #21 | Manually Block and Unblock an Account | Should |
| US #22 | Customer SMS and Push Notifications on Payment Completion and Failure | Must |
| US #23 | Failed Notification Retry and Undelivered Status Handling | Should |
| US #24 | Dynamic Configuration of Fee and Payment Limit Values | Should |
| US #25 | Audit Logging of Money Movements and Admin Actions | Must |
| US #26 | Daily Settlement File Reconciliation and Discrepancy Reporting | Should |
| US #27 | Customer Refund Request and Support Approval for Completed Payments | Could |
| US #28 | Admin Daily Financial and Failure Totals Report | Could |
| NFR-01 | Correctness | Must |
| NFR-02 | Performance | Must |
| NFR-03 | Resilience | Must |
| NFR-04 | Modifiability | Must |
| NFR-05 | Auditability | Must |
| NFR-06 | Testability | Must |

## 6. Ambiguities, Questions and Decisions

| Requirement / Topic | Ambiguity or Question | Team Decision / Assumption |
|---|---|---|
| US #2 – Customer Verification Upgrade | **A-01 – Basic to Verified Upgrade Through Mobile App** | A Basic customer is automatically upgraded to Verified if all their completed payment transactions have been performed through the mobile application. At least one completed payment must exist before this condition can be satisfied. |
| US #2 – Customer Verification Upgrade | **A-02 – Upgrade After Exceeding Payment Limits** | A Basic customer is automatically upgraded to Verified after exceeding their applicable payment limit more than five times (at least six rejected payment attempts).<br>Only attempts rejected specifically because of payment limit restrictions are counted. Other rejected transactions do not contribute to this count.<br>The upgrade is triggered automatically once the condition is met. |
| US #18 – Payment Limit Validation | **A-03 – Daily Limit Calculation** | The cumulative daily payment amount includes:<br>• Completed payments.<br>• Initiated payments.<br>• FundsHeld payments.<br>• SentToBiller payments.<br>• Unknown payments.<br>Failed payments are excluded.<br>A payment that has already been executed and subsequently refunded still counts toward the daily limit for the original payment date. |
| US #18 – Payment Limit Validation | **A-04 – Daily Limit Reset** | Daily limits are calculated using the calendar day in the Africa/Cairo timezone and reset at midnight. |
| US #18 – Payment Limit Validation | **A-05 – Amount Used for Limit Calculation** | Payment limits are calculated using the Total Amount (Bill Amount + Fee), because this represents the total amount committed by the customer's wallet. |
| US #9 – Pay Bill from Wallet | **A-06 – Funds Hold Calculation** | The system holds the complete Total Amount (Bill Amount + Fee) before sending the payment request to the biller.<br>The Ledger records the hold against the customer's wallet. The bill amount and fee are recorded separately when the transaction is successfully completed.<br>If the payment fails, the entire held amount is released. |
| US #9 – Pay Bill from Wallet | **A-07 – Customer Payment Confirmation** | Before executing a payment, the customer must review and confirm the biller, account number, bill amount, and applicable fee.<br>The customer must provide their payment PIN to authorize the transaction. An OTP is not required for every payment unless additional verification is triggered by a security rule |
| US #10 and US #14 – Idempotency and TopUpNet Callbacks | **A-08 – Idempotency Key Generation** | The mobile application generates a unique UUID for each new payment operation.<br>The same Idempotency Key must be reused when retrying the same logical request. A new key is generated only for a genuinely new payment operation. |
| US #10 and US #14 – Idempotency and TopUpNet Callbacks | **A-09 – Repeated Requests with Different Payloads** | If the same Idempotency Key is reused with a different payment payload (such as a different amount, biller, or customer account), the system rejects the request instead of executing it or returning an unrelated previous result.<br>For an identical retry, the system returns the previously stored payment result without executing the operation again. |
| US #10 and US #14 – Idempotency and TopUpNet Callbacks | **A-10 – Duplicate Callback Handling** | Each TopUpNet callback is identified using the provider's transaction reference.<br>If the same callback is received multiple times, the system processes it only once. Repeated callbacks must not create duplicate wallet credits or Ledger entries. |
| US #10 and US #14 – Idempotency and TopUpNet Callbacks | **A-11 – Conflicting or Out-of-Order Callbacks** | The system does not allow an older callback to overwrite a newer valid payment state.<br>If conflicting final callbacks are received (for example, Success followed by Failure), the transaction is flagged for reconciliation instead of automatically changing its final state or creating a second financial operation. |
| US #10 and US #14 – Idempotency and TopUpNet Callbacks | **A-12 – Callback Timeout** | If no callback is received within the initial 10-second timeout, the transaction is marked as Unknown rather than failed.<br>The held funds remain reserved until the actual outcome is confirmed through a later callback or reconciliation process.<br>A callback arriving several minutes later can still resolve the Unknown transaction. |
| US #4 and US #17 – Agent Cash and Agent-Assisted Payments | **A-13 – Agent Cash Top-Up** | When a customer deposits cash through an agent:<br>1. The agent identifies the customer using their registered phone number or account identifier.<br>2. The customer confirms the operation using an OTP.<br>3. The agent confirms that the physical cash has been received.<br>4. The customer's wallet is credited.<br>5. The equivalent amount is deducted from the assigned terminal's available operational balance.<br>The customer must receive a transaction confirmation. |
| US #4 and US #17 – Agent Cash and Agent-Assisted Payments | **A-16 – Agent Terminal Replenishment** | Each Agent terminal has an operational balance (Float) maintained by PayLink.<br>When the Agent needs to replenish the terminal, they contact PayLink. The company processes the recharge and credits the requested amount to the terminal's operational balance.<br>Every recharge is recorded in the Ledger and linked to the corresponding Agent and Terminal. |
| US #4 and US #17 – Agent Cash and Agent-Assisted Payments | **A-17 – Agent Commission Calculation** | The Agent earns a commission based on a predefined percentage of eligible transactions performed through their assigned terminal.<br>PayLink calculates the Agent's commission using transaction records stored in the Ledger.<br>Only successfully completed transactions are eligible for commission calculation. Failed transactions do not generate commissions, and refunded transactions result in the corresponding commission being reversed.<br>Agent commissions are recorded as separate financial obligations and must not be added to the terminal's operational balance. |
| US #4 and US #17 – Agent Cash and Agent-Assisted Payments | **A-18 – Agent Financial Settlement** | The Agent can request a commission settlement periodically (e.g., at the end of each month) or whenever they need to receive their earnings.<br>Upon receiving a settlement request, PayLink's Finance team reviews the Agent's Ledger records and calculates the total earned commission after accounting for previous settlements, reversals, and applicable adjustments.<br>The Agent provides their bank account details, and PayLink transfers the approved commission amount directly to their bank account.<br>Each settlement is recorded in the Ledger and linked to the corresponding Agent.<br>Settling the Agent's commission does not automatically affect the terminal's operational balance. |
| US #4 and US #17 – Agent Cash and Agent-Assisted Payments | **A-19 – Separation of Agent Financial Records** | PayLink maintains two independent financial records for each Agent:<br>• Terminal Operational Balance: Funds available to execute customer bill payments.<br>• Agent Commission Payable: Accumulated commissions earned by the Agent and awaiting settlement.<br>Both are tracked through the Ledger, but they represent different financial obligations and must never be treated as the same balance. |
| US #26 – Settlement Reconciliation | **A-17 – Unknown Payments Missing from Settlement Files** | When a valid, complete daily settlement file for a biller is processed during nightly reconciliation and an `Unknown` payment (whose timeout and retry window has elapsed) is absent from that file, the payment transitions from `Unknown` to `Failed` and its held funds are released back to the customer's available balance (per US #11 and US #26 Scenario 3).<br>If the settlement file itself is missing, delayed, or incomplete, the payment remains in `Unknown` with funds held until a valid file is processed (per A-18). |
| US #26 – Settlement Reconciliation | **A-18 – Missing or Invalid Settlement Files** | If a settlement file is missing, delayed, incomplete, or malformed, the reconciliation process must report the issue and avoid making final payment-state changes based on incomplete information.<br>The system retries processing when a valid file becomes available. |
| US #27 – Customer Refunds | **A-19 – Refund as a Separate Financial Operation** | A Completed payment remains Completed even after a refund.<br>A refund is represented by a separate Refund record linked to the original payment.<br>The Refund record has its own lifecycle, such as Pending, Completed, or Failed.<br>This avoids changing the historical outcome of a payment that was successfully executed. |
| US #27 – Customer Refunds | **A-20 – Refund Funding Source** | A refund for a Completed bill payment must be backed by a confirmed biller reversal or an explicitly approved PayLink-funded refund policy.<br>The system must not credit the customer before the refund funding is confirmed. |
| US #27 – Customer Refunds | **A-21 – Refund Amount and Fee** | The default refund policy should refund the Bill Amount, while the PayLink service fee remains non-refundable unless the refund is caused by a PayLink processing error or an explicitly approved exception.<br>For a full refund, the corresponding agent commission is reversed.<br>Partial refunds are supported only when the relevant biller allows partial reversals. |
| US #16 – Fee Calculation and Promotions | **A-22 – Centralized Fee Configuration** | All service fees must be calculated using a centralized fee configuration based on the service type, applicable verification level, and promotion eligibility.<br>Fee rules must not be independently hardcoded inside individual payment workflows.<br>The exact fee amounts and internet fee thresholds must be taken from the approved project fee policy, not guessed from examples. |
| US #16 – Fee Calculation and Promotions | **A-23 – Fee Rounding** | Percentage-based fees are calculated using decimal arithmetic and rounded to two decimal places using the Round Half Up rule. |
| US #16 – Fee Calculation and Promotions | **A-24 – Promotion Stacking** | Only one promotion can be applied to a single payment unless a specific promotion explicitly allows combining offers.<br>When multiple promotions are eligible, the system selects the most beneficial eligible promotion according to the configured priority rules. |
| Additional Business Rules – Velocity and Notifications | **A-25 – Velocity Rule and Temporary Account Restriction** | When a customer triggers a velocity rule (more than 5 payments within 60 seconds), the account is automatically restricted for 10 minutes, and a support review process starts.<br>The support team has a 10-minute review window to examine:<br>• The current account status.<br>• The customer's latest payment.<br>• Whether the payment activity appears normal or suspicious.<br>If suspicious activity is detected during the review, the support team applies a manual block (per US #21), keeping the restriction active indefinitely and returning the case to the customer for additional verification or clarification.<br>If no manual block is applied within the 10-minute window (or the activity is confirmed normal), the temporary velocity restriction automatically expires after 10 minutes (per US #19), restoring the customer's eligibility to initiate payments. |
| Additional Business Rules – Velocity and Notifications | **A-26 – Undelivered SMS Notifications** | Each notification is stored separately and linked to its related Payment ID or transaction reference.<br>When an SMS is marked as Undelivered:<br>1. The notification is added to a retry queue.<br>2. The system retries sending it at different intervals.<br>3. Each retry is tracked to prevent duplicate notification records.<br>4. If multiple notifications remain pending, the system may send one consolidated SMS informing the customer that they have pending notifications instead of sending multiple repetitive messages.<br>The full notification history remains available inside the application. |