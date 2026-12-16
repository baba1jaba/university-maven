pipeline {
    agent any

    parameters {
        choice(name: 'APP_ENV', choices: ['dev', 'test'], description: 'Application environment')
    }

    stages {
        stage('Build') {
            steps {
                bat 'mvn compile'
            }
        }
        stage('Static Analysis') {
            steps {
                bat 'mvn checkstyle:check'
            }
        }
        stage('Test') {
            steps {
                bat 'mvn test'
            }
            post {
                always {
                    junit 'target/surefire-reports/TEST-*.xml'
                }
            }
        }
        stage('Package') {
            steps {
                bat 'mvn package -DskipTests'
            }
        }
        stage('Configuration Check') {
            steps {
                script {
                    if (!(params.APP_ENV in ['dev', 'test'])) {
                        error('Unsupported environment')
                    }
                }
                withCredentials([string(credentialsId: 'university-admin-token', variable: 'APP_ADMIN_TOKEN')]) {
                    bat '@java "-Dapp.config=config/%APP_ENV%.properties" "-Dapp.expectedEnvironment=%APP_ENV%" -jar target/university-enrollment-1.0-SNAPSHOT-all.jar --check-config-and-admin'
                }
            }
        }
    }
}
