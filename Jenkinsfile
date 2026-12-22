def runCommand(String command) {
    if (isUnix()) {
        sh(script: 'set +x\n' + command)
    } else {
        bat(script: '@echo off\r\n' + command)
    }
}

pipeline {
    agent any

    parameters {
        choice(name: 'APP_ENV', choices: ['dev', 'test'], description: 'Cinema configuration')
    }

    options {
        skipDefaultCheckout()
    }

    stages {
        stage('Checkout') {
            steps {
                checkout scm
                script {
                    if (!(params.APP_ENV in ['dev', 'test'])) {
                        error('Select dev or test.')
                    }
                    env.APP_CONFIG = "config/${params.APP_ENV}.properties"
                }
            }
        }

        stage('Build') {
            steps {
                script {
                    runCommand('mvn -B clean compile')
                }
            }
        }

        stage('Static Analysis') {
            steps {
                script {
                    runCommand('mvn -B checkstyle:check')
                }
            }
        }

        stage('Test') {
            steps {
                script {
                    runCommand('mvn -B test')
                }
            }
        }

        stage('Package') {
            steps {
                script {
                    runCommand('mvn -B package -DskipTests')
                }
            }
        }

        stage('Configuration Check') {
            steps {
                script {
                    runCommand('java -jar target/cinema-system-1.0-SNAPSHOT.jar --check-config')
                }
            }
        }

        stage('Application Demo') {
            steps {
                withCredentials([string(credentialsId: 'cinema-cancel-key', variable: 'CINEMA_CANCEL_KEY')]) {
                    script {
                        runCommand('java -jar target/cinema-system-1.0-SNAPSHOT.jar --demo-admin')
                    }
                }
            }
        }
    }

    post {
        success {
            archiveArtifacts artifacts: 'target/cinema-system-1.0-SNAPSHOT.jar', fingerprint: true
        }
    }
}
