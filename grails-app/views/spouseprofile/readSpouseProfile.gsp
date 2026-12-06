<!doctype html>
<html>
<head>
  <meta name="layout" content="profile"/>
  <style>
  .wrap {
    max-width: 760px;
    margin: 0 auto
  }
  </style>
</head>

<body>
<div class="wrap">
  <glass:simpleTable
    cols="Name, E-Mail, Age, Religion, Smoking Habit, Drinking Habit"
    fields="Name, EMail, Age, Religion, SmokingHabit, DrinkingHabit"
    badgeFields="Age"
    badgeColors="Not Available:danger"
    data="${personalData}"
    searchable="false"
    isHeaderVertical="true"
    backAction="searchResults"
    backController="Search"
    backIcon="fas fa-chevron-left"
    homeAction="index"
    homeController="DBoard"
    homeIcon="fas fa-home"
    caption="Personal Details"
    rowCount="false">
  </glass:simpleTable>

  <g:if test="${familyData}">
    <glass:simpleTable
      cols="Marital Status, Children, Family Status, Family Type, Family Values, Disabilities, Height, Weight"
      fields="MaritalStatus, Children, FamilyStatus, FamilyType, FamilyValues, Disabilities, Height, Weight"
      data="${familyData}"
      searchable="false"
      isHeaderVertical="true"
      caption="Family Details"
      marginTop="1.2rem"
      rowCount="false">
    </glass:simpleTable>
  </g:if>
  <g:else>
    <glass:noData caption="Family Details"/>
  </g:else>

  <g:if test="${contactData}">
    <glass:simpleTable
      cols="Country, Mobile, E-Mail, Primary"
      fields="Country, Mobile, EMail, Primary"
      data="${contactData}"
      searchable="false"
      caption="Contact Details">
    </glass:simpleTable>
  </g:if>
  <g:else>
    <glass:noData caption="Contact Details"/>
  </g:else>

  <g:if test="${educationData}">
    <glass:simpleTable
      cols="Course, Institution, Institution Location, University, University Location, Highest"
      fields="Name, Institution, InstitutionLocation, University, UniversityLocation, Highest"
      data="${educationData}"
      searchable="false"
      caption="Education Details">
    </glass:simpleTable>
  </g:if>
  <g:else>
    <glass:noData caption="Education Details"/>
  </g:else>

  <g:if test="${professionData}">
    <glass:simpleTable
      cols="Designation, Organisation, Location, Category, Current, Country, Salary"
      fields="Designation, Organisation, Location, Category, Current, Country, Salary"
      data="${professionData}"
      searchable="false"
      caption="Profession Details">
    </glass:simpleTable>
  </g:if>
  <g:else>
    <glass:noData caption="Profession Details"/>
  </g:else>

  <g:if test="${addressData}">
    <glass:simpleTable
      cols="Type, Street, City, District, State, Country, Postal Code"
      fields="Type, Street, City, District, State, Country, PostalCode"
      data="${addressData}"
      searchable="false"
      caption="Addresses">
    </glass:simpleTable>
  </g:if>
  <g:else>
    <glass:noData caption="Address Details"/>
  </g:else>

  <g:if test="${hobbyData}">
    <glass:simpleTable
      cols="Hobby"
      fields="Hobby"
      data="${hobbyData}"
      searchable="false"
      caption="Hobbies">
    </glass:simpleTable>
  </g:if>
  <g:else>
    <glass:noData caption="Hobbies"/>
  </g:else>
</div>
</body>
</html>
