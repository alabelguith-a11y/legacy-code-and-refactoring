pipeline {
    agent any
    stages {
        stage('Build and test') {
            steps {
                dir('AltoroJ') {
                    sh './mvnw -B -ntp clean verify'
                }
            }
            post {
                always {
                    junit 'AltoroJ/target/surefire-reports/*.xml'
                }
            }
        }
        stage('SonarQube quality gate') {
            environment {
                SONAR_TOKEN = credentials('sonar-token')
            }
            steps {
                dir('AltoroJ') {
                    // qualitygate.wait makes the build fail when the new code is not good enough.
                    sh './mvnw -B -ntp org.sonarsource.scanner.maven:sonar-maven-plugin:5.9.0.7382:sonar -Dsonar.host.url=http://sonarqube:9000 -Dsonar.qualitygate.wait=true'
                }
            }
        }
    }
}
