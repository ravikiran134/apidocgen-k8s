# API Documentation

## 1. **DocumentationController**

### 1.1 **Class Overview**
`DocumentationController` is a REST controller responsible for generating documentation based on Java code and file name.

#### 1.1.1 **Fields**
- `documentationService`: An instance of `DocumentationServiceInf`, which handles the actual logic of generating documentation.

### 1.2 **Constructor**
The constructor initializes the `documentationService`.

```java
public DocumentationController(DocumentationServiceInf documentationService) {
    this.documentationService = documentationService;
}
```

#### 1.2.1 **Parameters**
- `documentationService`: A service interface for document generation logic.

### 1.3 **Endpoints**

#### 1.3.1 **`/api/docs/generate`**
##### **Description**:
Endpoint to generate documentation based on the provided Java code and file name.

##### **Method**: POST

##### **Parameters**

- **Java Code (Required)**: The Java code snippet for which documentation is required.
  - Type: String
  - Format: [Java source code]

- **File Name (Required)**: The name of the file to be used in the generated documentation.
  - Type: String
  - Format: [Valid filename with extension, e.g., "Example.java"]

##### **Request Body Example**:
```json
{
    "javaCode": "// Your Java code here",
    "fileName": "Example.java"
}
```

##### **Response**
- **HTTP Status Code**: `200 OK` (OK)
- **Body**:
  ```json
  {
      "fileName": "Example.java",
      "documentation": "Generated documentation content",
      "success": true,
      "errorMessage": ""
  }
  ```

#### 1.3.2 **Response Types**

- **DocumentationResponse**: An object containing the generated documentation.
  - `fileName`: The name of the file used in the documentation.
  - `documentation`: The actual content of the generated documentation.
  - `success`: A boolean indicating whether the operation was successful.
  - `errorMessage`: An error message if the operation failed.

## 2. **DTOs**

### 2.1 **DocumentationRequest**
#### 2.1.1 **Fields**
- **javaCode**: The Java code snippet for which documentation is required.
  - Type: String
  - Format: [Java source code]

- **fileName**: The name of the file to be used in the generated documentation.
  - Type: String
  - Format: [Valid filename with extension, e.g., "Example.java"]

#### 2.1.2 **Usage**
This DTO is used as a request body for the `/api/docs/generate` endpoint.

### 2.2 **DocumentationResponse**
#### 2.2.1 **Fields**
- **fileName**: The name of the file used in the documentation.
  - Type: String
  - Format: [Valid filename with extension, e.g., "Example.java"]

- **documentation**: The actual content of the generated documentation.
  - Type: String

- **success**: A boolean indicating whether the operation was successful.
  - Type: Boolean

- **errorMessage**: An error message if the operation failed.
  - Type: String

#### 2.2.2 **Usage**
This DTO is returned as a response in the `/api/docs/generate` endpoint.

# End of Documentation