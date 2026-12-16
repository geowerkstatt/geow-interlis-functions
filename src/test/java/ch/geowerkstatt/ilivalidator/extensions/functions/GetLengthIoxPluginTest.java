package ch.geowerkstatt.ilivalidator.extensions.functions;

import ch.interlis.ili2c.Ili2cFailure;
import ch.interlis.iox.IoxException;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;

class GetLengthIoxPluginTest {

    protected static final String TEST_DATA = "GetLength/TestData.xtf";
    ValidationTestHelper vh = null;

    @BeforeEach
    void setUp() {
        vh = new ValidationTestHelper();
        vh.addFunction(new GetLengthIoxPlugin());
    }

    @Test
    void mandatoryConstraintOnThis() throws Ili2cFailure, IoxException {
        vh.runValidation(new String[]{TEST_DATA}, new String[]{"GetLength/MandatoryConstraintThis.ili"});
        assertEquals(4, vh.getErrs().size());
        AssertionHelper.assertSingleConstraintError(vh, 0, "Constraint1");
        AssertionHelper.assertSingleConstraintError(vh, 0, "Constraint2");
        AssertionHelper.assertSingleConstraintError(vh, 3, "Constraint3");
        AssertionHelper.assertSingleConstraintError(vh, 3, "Constraint4");
    }

    @Test
    void setConstraintOnAll() throws Ili2cFailure, IoxException {
        vh.runValidation(new String[]{TEST_DATA}, new String[]{"GetLength/SetConstraintAll.ili"});
        assertEquals(3, vh.getErrs().size());
        AssertionHelper.assertNoConstraintError(vh, "Constraint1");
        AssertionHelper.assertNoConstraintError(vh, "Constraint2");
        AssertionHelper.assertConstraintErrors(vh, 1, "Constraint3");
        AssertionHelper.assertConstraintErrors(vh, 1, "Constraint4");
        AssertionHelper.assertConstraintErrors(vh, 1, "Constraint5");
    }

    @Test
    void setConstraintOnThis() throws Ili2cFailure, IoxException {
        vh.runValidation(new String[]{TEST_DATA}, new String[]{"GetLength/SetConstraintThis.ili"});
        assertEquals(2, vh.getErrs().size());
        AssertionHelper.assertSingleConstraintError(vh, 0, "Constraint2");
        AssertionHelper.assertSingleConstraintError(vh, 3, "Constraint3");
    }

    @Test
    void setConstraintOnThisWithBagOfStruct() throws Ili2cFailure, IoxException {
        vh.runValidation(new String[]{"GetLength/TestDataBagOf.xtf"}, new String[]{"GetLength/SetConstraintBagOf.ili"});
        assertEquals(2, vh.getErrs().size());
        AssertionHelper.assertNoConstraintError(vh, "Constraint1");
        AssertionHelper.assertSingleConstraintError(vh, 0, "Constraint2");
        AssertionHelper.assertNoConstraintError(vh, "Constraint3");
        AssertionHelper.assertSingleConstraintError(vh, 0, "Constraint4");

    }

    @Test
    void setConstraintOnAssociationOne2Many() throws Ili2cFailure, IoxException {
        vh.runValidation(new String[]{"GetLength/TestDataAssocOne2Many.xtf"}, new String[]{"GetLength/SetConstraintAssocOne2Many.ili"});
        AssertionHelper.assertNoConstraintError(vh, "Constraint1");

        AssertionHelper.assertSingleConstraintError(vh, 0, "Constraint2");

        AssertionHelper.assertSingleConstraintError(vh, 0, "Constraint3");
        AssertionHelper.assertSingleConstraintError(vh, 1, "Constraint3");

        AssertionHelper.assertSingleConstraintError(vh, 0, "Constraint4");
        AssertionHelper.assertSingleConstraintError(vh, 1, "Constraint4");
        AssertionHelper.assertSingleConstraintError(vh, 2, "Constraint4");

        AssertionHelper.assertNoConstraintError(vh, "Constraint5");
        AssertionHelper.assertSingleConstraintError(vh, 0, "Constraint6");
        assertEquals(7, vh.getErrs().size());
    }

    @Test
    void setConstraintOnAssociationMany2Many() throws Ili2cFailure, IoxException {
        vh.runValidation(new String[]{"GetLength/TestDataAssocMany2Many.xtf"}, new String[]{"GetLength/SetConstraintAssocMany2Many.ili"});
        AssertionHelper.assertNoConstraintError(vh, "Constraint1");

        AssertionHelper.assertSingleConstraintError(vh, 0, "Constraint2");

        AssertionHelper.assertSingleConstraintError(vh, 0, "Constraint3");
        AssertionHelper.assertSingleConstraintError(vh, 1, "Constraint3");

        AssertionHelper.assertSingleConstraintError(vh, 0, "Constraint4");
        AssertionHelper.assertSingleConstraintError(vh, 1, "Constraint4");
        AssertionHelper.assertSingleConstraintError(vh, 2, "Constraint4");

        AssertionHelper.assertSingleConstraintError(vh, 0, "Constraint5");
        AssertionHelper.assertSingleConstraintError(vh, 1, "Constraint5");
        AssertionHelper.assertSingleConstraintError(vh, 2, "Constraint5");
        AssertionHelper.assertSingleConstraintError(vh, 3, "Constraint5");

        AssertionHelper.assertNoConstraintError(vh, "Constraint6");
        AssertionHelper.assertSingleConstraintError(vh, 0, "Constraint7");
        AssertionHelper.assertNoConstraintError(vh, "Constraint8");
        assertEquals(11, vh.getErrs().size());
    }
}
