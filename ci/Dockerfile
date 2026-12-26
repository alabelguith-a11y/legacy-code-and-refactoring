FROM jenkins/jenkins:2.580.3-lts-jdk21
RUN jenkins-plugin-cli --plugins configuration-as-code git job-dsl junit pipeline-graph-view workflow-aggregator
COPY jenkins.yaml /usr/share/jenkins/jenkins.yaml
ENV CASC_JENKINS_CONFIG=/usr/share/jenkins/jenkins.yaml \
    JAVA_OPTS="-Djenkins.install.runSetupWizard=false -Xmx512m"
